package fr.eriniumgroup.skyzer.dev;

import com.mojang.brigadier.arguments.StringArgumentType;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestRegistry;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.gametest.framework.GameTestTicker;
import net.minecraft.gametest.framework.MultipleTestTracker;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Rotation;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.registries.ForgeRegistries;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.objectweb.asm.Type;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * GameTests du mod sur un serveur de production (copie du pack), où Forge les désactive : {@code /skzpacktests}
 * les enregistre et les lance ({@code /skzpacktests nom1 nom2} pour quelques-uns), le bilan va dans le journal. Actif seulement avec {@code -Dskyzer.essais=true}.
 * Monde plat obligatoire.
 */
@Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID)
public final class PackTests {

    private static final Logger LOG = LogManager.getLogger("skyzer-essais");
    private static MultipleTestTracker suivi;
    private static boolean enregistres;

    private static final Map<String, Integer> PARTICULES = new HashMap<>();

    private PackTests() {}

    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent e) {
        if (!Boolean.getBoolean("skyzer.essais")) {
            return;
        }
        e.getDispatcher().register(Commands.literal("skzpacktests").requires(s -> s.hasPermission(4))
                .executes(c -> lancer(c.getSource().getServer(), ""))
                .then(Commands.argument("noms", StringArgumentType.greedyString())
                        .executes(c -> lancer(c.getSource().getServer(), StringArgumentType.getString(c, "noms")))));
    }

    /** @param noms fragments de noms de tests ou de lots séparés par des espaces ; vide = tous. */
    private static int lancer(MinecraftServer server, String noms) {
        enregistrer();
        // Sur le serveur de GameTests le marché vivant n'est pas branché (MarketSetup) : les essais du Comptoir attendent
        // le prix fixe du catalogue. Sur un serveur de production il l'est, et chaque vente rabote le prix de quelques centimes.
        fr.eriniumgroup.skyzer.market.MarketSetup.uninstall();
        List<String> voulus = List.of(noms.toLowerCase(Locale.ROOT).trim().split(" +"));
        var tests = GameTestRegistry.getAllTestFunctions().stream()
                .filter(f -> voulus.stream().anyMatch((f.getTestName() + ' ' + f.getBatchName()).toLowerCase(Locale.ROOT)::contains))
                .toList();
        var infos = GameTestRunner.runTestBatches(GameTestRunner.groupTestsIntoBatches(tests),
                new BlockPos(0, -59, 0), Rotation.NONE, server.overworld(), GameTestTicker.SINGLETON, 8);
        suivi = new MultipleTestTracker(infos);
        LOG.info("[essais] {} GameTests lancés", suivi.getTotalCount());
        return suivi.getTotalCount();
    }

    private static void enregistrer() {
        if (enregistres) {
            return;
        }
        enregistres = true;
        Type holder = Type.getType(GameTestHolder.class);
        ModList.get().getModFileById(SkyzerBeyond.MOD_ID).getFile().getScanResult().getAnnotations().stream()
                .filter(a -> a.annotationType().equals(holder))
                .map(a -> a.clazz().getClassName()).distinct().sorted()
                // le bloc d'essai de la protection n'existe pas en production (écart E11) : ces essais ne peuvent pas tourner ici
                .filter(n -> !(n.endsWith(".ProtectionGameTests") && fr.eriniumgroup.skyzer.protection.ProtectionContent.TEST_PROTECTED == null))
                .forEach(PackTests::enregistrer);
        // classes sans @GameTestHolder, que le mod enregistre par RegisterGameTestsEvent (jamais émis en production)
        enregistrer("fr.eriniumgroup.skyzer.gametest.VigieGameTests");
        enregistrer("fr.eriniumgroup.skyzer.gametest.VigiePerfGameTests");
        enregistrer("fr.eriniumgroup.skyzer.dev.DomainLoad");
        if (ModList.get().isLoaded("ae2")) {
            enregistrer("fr.eriniumgroup.skyzer.compat.ae2.Ae2VigieGameTests");
        }
    }

    private static void enregistrer(String nom) {
        try {
            GameTestRegistry.register(Class.forName(nom));
        } catch (ClassNotFoundException ex) {
            LOG.error("[essais] classe de test introuvable : {}", nom, ex);
        }
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent e) {
        if (suivi == null || e.phase != TickEvent.Phase.END) {
            return;
        }
        // en production le serveur ne fait pas avancer les GameTests lui-même
        GameTestTicker.SINGLETON.tick();
        vider(e.getServer());
        if (suivi.isDone()) {
            LOG.info("[essais] particules envoyées aux faux joueurs : {}", PARTICULES.entrySet().stream()
                    .sorted(Map.Entry.<String, Integer>comparingByValue().reversed()).limit(15).toList());
            PARTICULES.clear();
            LOG.info("[essais] BILAN {} tests, {} échecs requis, {} échecs optionnels", suivi.getTotalCount(),
                    suivi.getFailedRequiredCount(), suivi.getFailedOptionalCount());
            for (GameTestInfo t : suivi.getFailedRequired()) {
                LOG.error("[essais] ÉCHEC {} : {}", t.getTestName(), String.valueOf(t.getError()));
            }
            suivi = null;
        }
    }

    /**
     * Les faux joueurs des essais n'ont pas de client : leurs paquets s'entassent en mémoire (4 millions de
     * particules, mémoire épuisée sur le pack). On ne garde que les messages, que les essais relisent.
     */
    private static void vider(MinecraftServer server) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p.connection.connection.channel() instanceof EmbeddedChannel canal) {
                canal.outboundMessages().removeIf(m -> {
                    if (m instanceof ClientboundLevelParticlesPacket part) {
                        PARTICULES.merge(String.valueOf(ForgeRegistries.PARTICLE_TYPES.getKey(
                                part.getParticle().getType())), 1, Integer::sum);
                    }
                    return !(m instanceof ClientboundSystemChatPacket);
                });
            }
        }
    }
}
