package fr.eriniumgroup.skyzer.gametest;

import com.electronwill.nightconfig.core.file.FileWatcher;
import net.minecraft.world.level.GameRules;
import net.minecraftforge.event.server.ServerStartedEvent;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import net.minecraft.gametest.framework.GameTestBatch;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraftforge.event.server.ServerAboutToStartEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ConfigTracker;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;

/**
 * Essais ciblés : {@code gradlew runGameTestServer -Pessais=crew,domain} ne joue que les essais dont le lot ou le nom
 * contient un de ces mots. Sans la propriété, tout est joué.
 */
@Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID)
public final class GameTestFilter {

    private GameTestFilter() {}

    /** La nuit tombe pendant les essais : un creeper attiré par un joueur d'essai casserait les blocs du voisin. */
    @SubscribeEvent
    public static void noMonsters(ServerStartedEvent e) {
        if (e.getServer() instanceof GameTestServer server) {
            server.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, server);
            stopWatchingConfigs();
        }
    }

    /**
     * Un essai qui coupe un réglage puis le rétablit écrit deux fois le fichier. Relu par Forge entre les deux, il garderait la
     * première valeur pour tous les essais suivants.
     */
    private static void stopWatchingConfigs() {
        ConfigTracker.INSTANCE.fileMap().values().stream().filter(c -> c.getModId().equals(SkyzerBeyond.MOD_ID) && c.getConfigData() != null)
                .forEach(c -> FileWatcher.defaultInstance().removeWatch(c.getFullPath()));
    }

    @SubscribeEvent
    public static void onStart(ServerAboutToStartEvent e) throws IllegalAccessException {
        String only = System.getProperty("skyzer.essais", "");
        if (only.isBlank() || !(e.getServer() instanceof GameTestServer server)) {
            return;
        }
        List<String> words = List.of(only.toLowerCase(Locale.ROOT).split(","));
        for (Field f : GameTestServer.class.getDeclaredFields()) {
            // le champ des lots d'essais, retrouvé par son contenu : son nom change une fois le jeu remappé
            f.setAccessible(true);
            if (Modifier.isStatic(f.getModifiers()) || !(f.get(server) instanceof Collection<?> c) || c.isEmpty()
                    || !(c.iterator().next() instanceof GameTestBatch)) {
                continue;
            }
            List<GameTestBatch> kept = new ArrayList<>();
            for (Object o : c) {
                GameTestBatch b = (GameTestBatch) o;
                var tests = b.getTestFunctions().stream().filter(t -> {
                    String name = (b.getName() + " " + t.getTestName()).toLowerCase(Locale.ROOT);
                    return words.stream().anyMatch(name::contains);
                }).toList();
                if (!tests.isEmpty()) {
                    kept.add(new GameTestBatch(b.getName(), tests, b::runBeforeBatchFunction, b::runAfterBatchFunction));
                }
            }
            if (kept.isEmpty()) {
                throw new IllegalStateException("aucun essai ne correspond à « " + only + " »");
            }
            f.set(server, kept);
            SkyzerBeyond.LOGGER.info("[Essais] filtre « {} » : {} lots gardés", only, kept.size());
        }
    }
}
