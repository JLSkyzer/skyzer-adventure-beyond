package fr.eriniumgroup.skyzer.dev;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.ClientCommandHandler;
import org.apache.logging.log4j.LogManager;

import java.util.ArrayList;
import java.util.List;

import static fr.eriniumgroup.skyzer.dev.FilmKit.faire;
import static fr.eriniumgroup.skyzer.dev.FilmKit.souple;

/**
 * Capture EriPulse côté jeu, sur la copie du pack ({@code -Dskyzer.film=pulse}) : trois minutes d'un monde solo neuf, sans la
 * caméra du film. Le journal date chaque scène par rapport au début de la capture.
 */
final class PulseScenario implements FilmScenario {

    private static final int SECONDS = 180;
    private static long start;

    @Override
    public String id() {
        return "pulse";
    }

    @Override
    public boolean titre() {
        return true;
    }

    @Override
    public boolean login() {
        return true;
    }

    private static void scene(List<FilmStep> s, String what, java.util.function.Consumer<Minecraft> each, int seconds) {
        long[] t = new long[1];
        s.add(FilmStep.of(what, mc -> {
            t[0] = System.currentTimeMillis();
            LogManager.getLogger("skyzer-film").info("[pulse] {} s : {}", (t[0] - start) / 1000, what);
        }).until(mc -> {
            each.accept(mc);
            return System.currentTimeMillis() - t[0] >= seconds * 1000L;
        }).hold(0));
    }

    private static void walkAround(Minecraft mc) {
        mc.player.setYRot((System.currentTimeMillis() - start) % 24_000 / 24_000f * 360f);
        mc.player.setXRot(5);
    }

    @Override
    public List<FilmStep> steps() {
        List<FilmStep> s = new ArrayList<>();
        faire(s, "Écran titre", mc -> {
            FilmRunner.couper(true);
            MenusScenario.lockWindow(mc);
        }, 3000);
        faire(s, "Un monde solo neuf", mc -> WorldsScenario.create(mc, "essai-pulse"), 2000);
        for (int k = 0; k < 6; k++) {
            souple(s, "Création du monde", WarehouseScenario::accepted, mc -> WarehouseScenario.accepted(mc) && mc.level != null && mc.player != null, 80_000, 500, FilmActions::screenName);
        }
        s.add(FilmStep.of("Entrée dans le monde", mc -> {}).until(mc -> mc.level != null && mc.player != null).hold(10_000));
        s.add(FilmStep.of("Page d'accueil refermée", mc -> {
            if (mc.screen != null) {
                FilmActions.keyOnScreen(mc, 256);
            }
        }).hold(2000));
        faire(s, "Réglages d'un joueur", mc -> {
            if (mc.screen != null) {
                mc.setScreen(null);
            }
            mc.options.hideGui = false;
            FilmActions.cmd(mc, "difficulty normal");
            FilmActions.cmd(mc, "time set day");
        }, 45_000);
        s.add(FilmStep.of("Capture EriPulse", mc -> {
            start = System.currentTimeMillis();
            ClientCommandHandler.runCommand("eripulsec deep " + SECONDS);
        }).hold(100));
        scene(s, "sur place, on regarde autour", PulseScenario::walkAround, 40);
        faire(s, "Décollage", mc -> {
            mc.player.getAbilities().flying = true;
            mc.player.setDeltaMovement(0, 1.2, 0);
        }, 700);
        scene(s, "vol en ligne droite, terrain neuf", mc -> {
            int ground = mc.level.getHeight(Heightmap.Types.MOTION_BLOCKING, mc.player.getBlockX(), mc.player.getBlockZ());
            mc.player.setYRot(-90);
            mc.player.setXRot(12);
            mc.player.getAbilities().flying = true;
            mc.player.setDeltaMovement(new Vec3(0.9, Math.max(-.3, Math.min(.5, (ground + 22 - mc.player.getY()) * .1)), 0));
        }, 70);
        scene(s, "sur place, après le vol", mc -> {
            mc.player.setDeltaMovement(Vec3.ZERO);
            walkAround(mc);
        }, 25);
        faire(s, "Inventaire", mc -> mc.setScreen(new InventoryScreen(mc.player)), 100);
        scene(s, "inventaire ouvert, avec JEI", mc -> {}, 20);
        faire(s, "Inventaire refermé", mc -> mc.player.closeContainer(), 100);
        scene(s, "sur place, fin de la capture", PulseScenario::walkAround, SECONDS - 40 - 70 - 25 - 20 + 5);
        faire(s, "Statut", mc -> ClientCommandHandler.runCommand("eripulsec status"), 500);
        faire(s, "Écriture du rapport", mc -> {}, 45_000);
        faire(s, "Statut, fin", mc -> ClientCommandHandler.runCommand("eripulsec status"), 1000);
        return s;
    }
}
