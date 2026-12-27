package fr.eriniumgroup.skyzer.dev;

import fr.eriniumgroup.skyzer.gametest.TestPlayers;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.levelgen.Heightmap;
import org.apache.logging.log4j.LogManager;

import java.util.ArrayList;
import java.util.List;

/**
 * Capture EriPulse côté serveur, sur la copie du pack ({@code /skzpacktests pulse_charge}) : trois minutes avec huit faux joueurs,
 * cinq qui bâtissent chacun chez soi et trois qui explorent du terrain neuf.
 */
@net.minecraftforge.gametest.PrefixGameTestTemplate(false)
public final class PulseLoad {

    private static final int BUILDERS = 5, WALKERS = 3, SECONDS = 180, WARM = 1200;

    private PulseLoad() {}

    private static void place(ServerLevel level, ServerPlayer p, double x, double z) {
        level.getChunk((int) Math.floor(x) >> 4, (int) Math.floor(z) >> 4);
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(x), (int) Math.floor(z));
        p.teleportTo(level, x, y, z, -90, 10);
        // sans client pour confirmer la position, les chunks autour du joueur ne suivraient pas
        level.getChunkSource().move(p);
    }

    @GameTest(templateNamespace = "skyzer_beyond", template = "empty3x3x3", batch = "pulse_charge", timeoutTicks = 12_000)
    public static void pulse_charge(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        // loin de tout essai précédent, pour que l'exploration crée vraiment du terrain
        int base = 40_000 + (int) (System.currentTimeMillis() / 60_000 % 5_000) * 400;
        List<ServerPlayer> all = new ArrayList<>();
        for (int i = 0; i < BUILDERS + WALKERS; i++) {
            ServerPlayer p = TestPlayers.join(h, "Pulse" + i);
            p.setGameMode(i < BUILDERS ? GameType.SURVIVAL : GameType.CREATIVE);
            p.setInvulnerable(true);
            all.add(p);
        }
        List<ServerPlayer> builders = all.subList(0, BUILDERS), walkers = all.subList(BUILDERS, all.size());
        for (int i = 0; i < BUILDERS; i++) {
            place(level, builders.get(i), base + i * 480 + .5, base + .5);
            BlockPos at = builders.get(i).blockPosition();
            DomainLoad.furnish(level, at);
        }
        for (int i = 0; i < WALKERS; i++) {
            place(level, walkers.get(i), base + .5, base + 2_000 + i * 800 + .5);
        }
        for (int t = 1; t <= WARM + SECONDS * 20 + 400; t++) {
            int tick = t;
            h.runAfterDelay(t, () -> {
                DomainLoad.live(level, builders, tick);
                if (tick > WARM && tick % 10 == 0) { // huit blocs par seconde : un joueur qui file en élytres ralenties ou à cheval
                    walkers.forEach(p -> place(level, p, p.getX() + 4, p.getZ()));
                }
            });
        }
        h.runAfterDelay(WARM, () -> DomainLoad.command(level, "eripulse deep " + SECONDS));
        h.runAfterDelay(WARM + SECONDS * 20 + 300, () -> {
            DomainLoad.command(level, "eripulse status");
            LogManager.getLogger("skyzer-essais").info("[essais] pulse : base {}, joueurs {}", base, all.size());
        });
        h.runAfterDelay(WARM + SECONDS * 20 + 420, () -> {
            all.forEach(TestPlayers::leave);
            h.succeed();
        });
    }
}
