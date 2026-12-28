package fr.eriniumgroup.skyzer.client.web;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import fr.eriniumgroup.skyzer.mixin.client.SlotAccessor;
import fr.eriniumgroup.skyzer.web.HybridMenu;
import fr.eriniumgroup.skyzer.web.WebSlotZone;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Les vraies cases d'un écran web, rangées là où la page a laissé leur place. Une case vaut un nombre entier de pixels de
 * fenêtre par pixel d'objet : même taille à l'œil quelle que soit l'échelle d'interface, objets nets. Une zone que la page
 * ne montre pas sort de l'écran.
 */
final class PageSlots {

    private static final int AWAY = -10_000;
    private static final int LINE = 0xFF2C3850, HOLE = 0xFF0A0F1B, UNDER = 0xFF1C2740;

    /** Une case et sa place dans sa zone. */
    private record Home(Slot slot, String zone, int column, int row) {}

    private final List<Home> homes = new ArrayList<>();
    private int scale = 1;

    <M extends AbstractContainerMenu & HybridMenu> PageSlots(M menu) {
        List<WebSlotZone> zones = menu.zones();
        for (Slot s : menu.slots) {
            WebSlotZone z = zones.stream().filter(k -> k.contains(s.x, s.y)).findFirst().orElse(null);
            homes.add(new Home(s, z == null ? "" : z.id(), z == null ? 0 : (s.x - 1 - z.x()) / 18, z == null ? 0 : (s.y - 1 - z.y()) / 18));
            put(s, AWAY, AWAY);
        }
    }

    private static void put(Slot s, int x, int y) {
        ((SlotAccessor) s).skyzer$setX(x);
        ((SlotAccessor) s).skyzer$setY(y);
    }

    /** Pixels de fenêtre par pixel d'objet, pour cette échelle de page. */
    static int scaleFor(double pageScale) {
        return Math.max(1, (int) Math.floor(pageScale * 1.5 + 0.35));
    }

    void scale(double pageScale) {
        scale = scaleFor(pageScale);
    }

    int scale() {
        return scale;
    }

    /** Côté d'une case, en pixels de page. */
    double cell(double pageScale) {
        return 18 * scale / pageScale;
    }

    /** Range les cases : {@code {zone: [x, y]}}, coin haut gauche de chaque zone en pixels de page. */
    void place(JsonObject at, double pageScale) {
        for (Home h : homes) {
            JsonElement e = at.get(h.zone);
            if (e instanceof JsonArray a && a.size() == 2) {
                put(h.slot, (int) Math.round(a.get(0).getAsDouble() * pageScale / scale) + 1 + h.column * 18,
                        (int) Math.round(a.get(1).getAsDouble() * pageScale / scale) + 1 + h.row * 18);
            } else {
                put(h.slot, AWAY, AWAY);
            }
        }
    }

    /** Vrai si le point (repère des cases) tombe sur une case, bord compris. */
    boolean over(double x, double y) {
        for (Home h : homes) {
            if (h.slot.isActive() && x >= h.slot.x - 1 && y >= h.slot.y - 1 && x < h.slot.x + 17 && y < h.slot.y + 17) {
                return true;
            }
        }
        return false;
    }

    /** Fond des cases, dans le repère des pixels de fenêtre : un trait partagé entre deux cases voisines. */
    void draw(GuiGraphics g, double pageScale, double mouseX, double mouseY) {
        int t = Math.max(1, (int) Math.round(pageScale)), side = 18 * scale;
        for (Home h : homes) {
            if (h.slot.x <= AWAY || !h.slot.isActive()) {
                continue;
            }
            int x = (h.slot.x - 1) * scale, y = (h.slot.y - 1) * scale;
            boolean under = mouseX >= x && mouseY >= y && mouseX < x + side && mouseY < y + side;
            g.fill(x, y, x + side + t, y + side + t, LINE);
            g.fill(x + t, y + t, x + side, y + side, under ? UNDER : HOLE);
        }
    }

    /** Où sont les zones montrées, pour les essais : coin de la première case, en pixels de fenêtre. */
    Map<String, int[]> shown() {
        Map<String, int[]> out = new java.util.TreeMap<>();
        for (Home h : homes) {
            if (h.slot.x > AWAY && h.column == 0 && h.row == 0) {
                out.put(h.zone, new int[]{(h.slot.x - 1) * scale, (h.slot.y - 1) * scale});
            }
        }
        return out;
    }
}
