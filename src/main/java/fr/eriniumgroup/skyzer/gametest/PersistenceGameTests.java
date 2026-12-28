package fr.eriniumgroup.skyzer.gametest;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.core.persistence.SkyzerData;
import fr.eriniumgroup.skyzer.core.persistence.WorldPaths;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

/** GameTests de la persistance, des dossiers du monde, des joueurs de test et des registres. */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PersistenceGameTests {

    private PersistenceGameTests() {}

    private static ProbeData probe(MinecraftServer s) {
        return SkyzerData.get(s, "gametest_probe", ProbeData::load, ProbeData::new);
    }

    @GameTest(template = "empty3x3x3")
    public static void skyzerDataRendLaMemeInstance(GameTestHelper h) {
        MinecraftServer s = h.getLevel().getServer();
        if (probe(s) != probe(s)) {
            h.fail("deux appels ont rendu deux instances");
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void skyzerDataEcritSousLeDossierDuMonde(GameTestHelper h) {
        MinecraftServer s = h.getLevel().getServer();
        ProbeData a = probe(s);
        a.counter++;
        a.setDirty();
        s.overworld().save(null, false, false); // poste LevelEvent.Save
        Path file = WorldPaths.root(s).resolve("gametest_probe.dat");
        Path old = s.getWorldPath(LevelResource.ROOT).resolve("data").resolve("skyzer_beyond_gametest_probe.dat");
        if (a.isDirty()) {
            h.fail("toujours sale après la sauvegarde");
        }
        // l'écriture se fait sur un autre fil
        h.succeedWhen(() -> {
            h.assertTrue(Files.exists(file), "fichier absent : " + file);
            h.assertFalse(Files.exists(old), "écrit dans l'ancien dossier data/ : " + old);
            try (Stream<Path> l = Files.list(WorldPaths.root(s))) {
                h.assertFalse(l.anyMatch(p -> p.getFileName().toString().endsWith(".tmp")), "temporaire laissé");
            } catch (IOException e) {
                h.fail(e.toString());
            }
        });
    }

    @GameTest(template = "empty3x3x3")
    public static void probeDataAllerRetour(GameTestHelper h) {
        ProbeData a = probe(h.getLevel().getServer());
        a.counter = 42;
        if (ProbeData.load(a.save(new net.minecraft.nbt.CompoundTag())).counter != 42) {
            h.fail("compteur perdu");
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void worldPathsCreeLeDossier(GameTestHelper h) {
        Path p = WorldPaths.of(h.getLevel().getServer(), "sceau");
        if (!p.endsWith(Path.of("skyzer_beyond", "sceau")) || !Files.isDirectory(p)) {
            h.fail("dossier incorrect : " + p);
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void unJoueurDeTestEntreEnJeu(GameTestHelper h) {
        ServerPlayer p = TestPlayers.join(h, "EssaiJoin");
        if (h.getLevel().getServer().getPlayerList().getPlayer(p.getUUID()) != p || p.connection == null) {
            h.fail("joueur non enregistré");
        }
        TestPlayers.leave(p);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void lOngletPrincipalEstEnregistre(GameTestHelper h) {
        if (!BuiltInRegistries.CREATIVE_MODE_TAB.containsKey(SkyzerBeyond.id("main"))) {
            h.fail("onglet skyzer_beyond:main absent");
        }
        h.succeed();
    }
}
