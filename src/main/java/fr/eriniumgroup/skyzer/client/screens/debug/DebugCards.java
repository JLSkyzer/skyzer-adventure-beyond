package fr.eriniumgroup.skyzer.client.screens.debug;

import fr.eriniumgroup.skyzer.core.progress.SkyzerOrder;
import fr.eriniumgroup.skyzer.economy.Money;
import fr.eriniumgroup.skyzer.screens.debug.DebugSummary;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.language.I18n;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Dessin des cartes : palette de l'identité du mod ({@code docs/IDENTITE.md}), tout en un seul lot. */
final class DebugCards {

    private static final int BACKGROUND = 0xEB0B0F1A;
    private static final int BORDER = 0xFF263042;
    private static final int DAWN = 0xFFFF7A45;
    private static final int TITLE = 0xFFFFC9A8;
    private static final int TEXT = 0xFFE8EEFC;
    private static final int DIM = 0xFF8B949E;
    private static final int GOLD = 0xFFFBBF24;
    private static final int[] ORDER_COLORS = {0xFF3EE6C4, 0xFFFB923C, 0xFFA855F7};
    private static final String KEY = "skyzer_beyond.screens.f3.";
    private static final int LINE = 10;
    private static final int MARGIN = 2;
    private static final int GAP = 3;

    private record Line(String text, int color) {}

    private record Box(String title, List<Line> lines) {
        int height() {
            return 6 + LINE * (lines.size() + 1);
        }
    }

    private DebugCards() {}

    static void draw(GuiGraphics g, DebugLines.Classified classified, DebugSummary summary) {
        List<Box> left = new ArrayList<>();
        add(left, "position", classified, DebugLines.Card.POSITION);
        add(left, "world", classified, DebugLines.Card.WORLD);
        add(left, "target", classified, DebugLines.Card.TARGET);
        List<Box> right = new ArrayList<>();
        right.add(skyzer(summary));
        add(right, "performance", classified, DebugLines.Card.PERFORMANCE);
        add(right, "mods", classified, DebugLines.Card.MODS);

        // petits écrans : les deux colonnes sont réduites ensemble pour tenir en hauteur
        int tallest = Math.max(height(left), height(right));
        float scale = Math.max(0.5f, Math.min(1, (g.guiHeight() - 2f * MARGIN) / Math.max(1, tallest)));
        int width = (int) (g.guiWidth() / scale);
        g.pose().pushPose();
        try {
            g.pose().scale(scale, scale, 1);
            g.drawManaged(() -> {
                column(g, left, MARGIN, width, false);
                column(g, right, width - MARGIN, width, true);
            });
        } finally {
            g.pose().popPose();
        }
    }

    private static void add(List<Box> boxes, String key, DebugLines.Classified classified, DebugLines.Card card) {
        List<String> lines = classified.cards().get(card);
        if (lines != null && !lines.isEmpty()) {
            boxes.add(new Box(I18n.get(KEY + "card." + key), lines.stream().map(s -> new Line(s, TEXT)).toList()));
        }
    }

    private static Box skyzer(DebugSummary s) {
        List<Line> lines = new ArrayList<>();
        String none = I18n.get(KEY + "unavailable");
        String balance = s == null || s.balanceCents() < 0 ? none : Money.format(s.balanceCents(), locale());
        lines.add(new Line(I18n.get(KEY + "balance", balance), GOLD));
        lines.add(new Line(I18n.get(KEY + "contracts",
                s == null || s.contractsActive() < 0 ? none : String.valueOf(s.contractsActive())), TEXT));
        lines.add(new Line(I18n.get(KEY + "messengers",
                s == null || s.messengersInFlight() < 0 ? none : String.valueOf(s.messengersInFlight())), TEXT));
        SkyzerOrder[] orders = SkyzerOrder.values();
        for (int i = 0; i < orders.length; i++) {
            boolean known = s != null && i < s.reputation().length;
            String value = known ? I18n.get(KEY + "reputation", s.reputation()[i], s.tiers()[i]) : none;
            String name = I18n.get(KEY + "order." + orders[i].name().toLowerCase(Locale.ROOT));
            lines.add(new Line(name + " : " + value, i < ORDER_COLORS.length ? ORDER_COLORS[i] : DIM));
        }
        return new Box(I18n.get(KEY + "card.skyzer"), lines);
    }

    private static Locale locale() {
        String code = Minecraft.getInstance().getLanguageManager().getSelected();
        return code.startsWith("fr") ? Locale.FRANCE : Locale.US;
    }

    private static int height(List<Box> boxes) {
        return boxes.stream().mapToInt(b -> b.height() + GAP).sum();
    }

    private static void column(GuiGraphics g, List<Box> boxes, int edge, int screenWidth, boolean rightAligned) {
        Font font = Minecraft.getInstance().font;
        int max = Math.max(60, screenWidth / 2 - MARGIN - GAP);
        int y = MARGIN;
        for (Box box : boxes) {
            int w = font.width(box.title());
            for (Line line : box.lines()) {
                w = Math.max(w, font.width(line.text()));
            }
            w = Math.min(max, w + 10);
            int x = rightAligned ? edge - w : edge;
            int h = box.height();
            g.fill(x, y, x + w, y + h, BACKGROUND);
            g.renderOutline(x, y, w, h, BORDER);
            diamond(g, x, y);
            diamond(g, x + w - 1, y + h - 1);
            g.drawString(font, box.title(), x + 5, y + 4, TITLE, false);
            int ty = y + 4 + LINE;
            for (Line line : box.lines()) {
                String text = font.width(line.text()) > w - 10
                        ? font.plainSubstrByWidth(line.text(), w - 10 - font.width("…")) + "…" : line.text();
                g.drawString(font, text, x + 5, ty, line.color(), false);
                ty += LINE;
            }
            y += h + GAP;
        }
    }

    private static void diamond(GuiGraphics g, int cx, int cy) {
        g.fill(cx, cy - 2, cx + 1, cy + 3, DAWN);
        g.fill(cx - 1, cy - 1, cx + 2, cy + 2, DAWN);
        g.fill(cx - 2, cy, cx + 3, cy + 1, DAWN);
    }
}
