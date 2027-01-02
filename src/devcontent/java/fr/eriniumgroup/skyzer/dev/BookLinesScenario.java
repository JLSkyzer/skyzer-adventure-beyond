package fr.eriniumgroup.skyzer.dev;

import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

import static fr.eriniumgroup.skyzer.dev.FilmActions.*;
import static fr.eriniumgroup.skyzer.dev.FilmKit.*;

/** Les fils du livre et de l'éditeur doivent toucher le centre des quêtes à toutes les tailles de fenêtre. */
final class BookLinesScenario implements FilmScenario {

    /** La première est celle où Killian a vu le défaut : la page y est agrandie 2,52 fois. */
    private static final int[][] SIZES = {{2560, 1361}, {1280, 720}, {1920, 1009}, {1000, 600}};

    private int number;

    @Override
    public String id() {
        return "livre-fils";
    }

    @Override
    public boolean titre() {
        return true;
    }

    @Override
    public boolean login() {
        return true;
    }

    private void photo(List<FilmStep> s, String name) {
        MenusScenario.photo(s, "film-" + id(), ++number, name);
    }

    private static void size(Minecraft mc, int[] z) {
        GLFW.glfwSetWindowSize(mc.getWindow().getWindow(), z[0], z[1]);
        mc.resizeDisplay();
    }

    @Override
    public List<FilmStep> steps() {
        List<FilmStep> s = new ArrayList<>();
        MenusScenario.arrive(s);
        for (String page : new String[] {"book", "editor"}) {
            for (int[] z : SIZES) {
                String tag = page + "-" + z[0] + "x" + z[1];
                faire(s, "Fenêtre " + tag, mc -> size(mc, z), 1200);
                souple(s, tag, mc -> cmd(mc, "skz chronicles " + page), FilmActions::painted, 20_000, 3000);
                photo(s, tag);
                if (z == SIZES[0]) {
                    faire(s, "Ancien tracé " + page, mc -> page(mc, "var e=document.querySelector('.cv-s');e.style.width=e.style.height='1px';"), 1200);
                    photo(s, tag + "-ancien");
                }
                faire(s, "Refermé " + tag, mc -> mc.setScreen(null), 600);
            }
        }
        faire(s, "Fenêtre du film", mc -> size(mc, new int[] {1280, 720}), 800);
        return s;
    }
}
