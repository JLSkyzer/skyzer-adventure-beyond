package fr.eriniumgroup.skyzer.client.screens.tab;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.client.screens.debug.ClientDebugSummary;
import fr.eriniumgroup.skyzer.client.screens.skin.MenuSkin;
import fr.eriniumgroup.skyzer.economy.Money;
import fr.eriniumgroup.skyzer.mixin.client.PlayerTabOverlayAccessor;
import fr.eriniumgroup.skyzer.screens.ScreensClientConfig;
import fr.eriniumgroup.skyzer.screens.debug.DebugSummary;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.level.GameType;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.Scoreboard;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * La liste des joueurs (touche Tab), en solo comme en ligne : nom du monde ou du serveur, un joueur par ligne, et ses propres
 * chiffres en bas. L'ordre, les noms décorés, l'en-tête et le pied envoyés par le serveur restent les siens.
 */
public final class PlayerListHud {

    private static final int ROW = 13;
    private static final int COLUMN = 168;
    private static final int GAP = 6;
    private static final int PAD = 10;
    private static final int TEXT = 0xFFE8EEFC;
    private static final int DIM = 0xFF8B949E;
    private static final int GOLD = 0xFFFBBF24;
    private static final int AURORA = 0xFF3EE6C4;
    private static final int RED = 0xFFEF4444;

    private static boolean broken;

    private PlayerListHud() {}

    /** Vrai pendant que la liste est montrée : le résumé du joueur est alors demandé au serveur. */
    public static boolean showing() {
        Minecraft mc = Minecraft.getInstance();
        return !broken && mc.player != null && mc.level != null && mc.options.keyPlayerList.isDown()
                && ScreensClientConfig.get(ScreensClientConfig.ENABLED) && ScreensClientConfig.get(ScreensClientConfig.TAB_ENABLED);
    }

    public static void onOverlay(RenderGuiOverlayEvent.Pre e) {
        if (!e.getOverlay().id().equals(VanillaGuiOverlay.PLAYER_LIST.id()) || !showing()) {
            return;
        }
        try {
            // d'autres mods (Jade) s'effacent derrière la liste en lisant cet indicateur
            Minecraft.getInstance().gui.getTabList().setVisible(true);
            draw(Minecraft.getInstance(), e.getGuiGraphics());
            e.setCanceled(true);
        } catch (RuntimeException | LinkageError error) {
            broken = true;
            SkyzerBeyond.LOGGER.warn("[skyzer_beyond] player list disabled for this session, Minecraft's is back", error);
        }
    }

    private static void draw(Minecraft mc, GuiGraphics g) {
        Font font = mc.font;
        PlayerTabOverlayAccessor list = (PlayerTabOverlayAccessor) mc.gui.getTabList();
        List<PlayerInfo> players = list.skyzer$players();
        int room = Math.max(1, (g.guiHeight() - 120) / ROW);
        int columns = Math.max(1, Math.min((players.size() + room - 1) / room, Math.max(1, (g.guiWidth() - 40) / (COLUMN + GAP))));
        int rows = Math.min(room, (players.size() + columns - 1) / columns);
        int shown = Math.min(players.size(), rows * columns);
        int inner = Math.max(COLUMN + 40, columns * COLUMN + (columns - 1) * GAP);

        List<FormattedCharSequence> header = lines(font, list.skyzer$header(), inner);
        List<FormattedCharSequence> footer = lines(font, list.skyzer$footer(), inner);
        int height = 40 + header.size() * 10 + rows * ROW + (players.size() > shown ? 12 : 0) + 24 + footer.size() * 10;
        int w = inner + 2 * PAD, x = (g.guiWidth() - w) / 2, y = 12;

        g.pose().pushPose();
        g.pose().translate(0, 0, 200);
        MenuSkin.box(g, x, y, w, height, 0xEB0B0F1A, MenuSkin.BORDER, true);
        int centre = x + w / 2, cy = y + 10;
        MenuSkin.title(g, Component.literal(font.plainSubstrByWidth(place(mc), inner - 40)), centre, cy);
        cy += 16;
        g.drawCenteredString(font, Component.translatable("skyzer_beyond.screens.tab.online", players.size()), centre, cy, DIM);
        cy += 13;
        cy = text(g, font, header, centre, cy);

        int left = x + PAD + (inner - (columns * COLUMN + (columns - 1) * GAP)) / 2;
        for (int i = 0; i < shown; i++) {
            row(mc, g, font, players.get(i), left + (i / rows) * (COLUMN + GAP), cy + (i % rows) * ROW);
        }
        cy += rows * ROW;
        if (players.size() > shown) {
            g.drawCenteredString(font, Component.translatable("skyzer_beyond.screens.tab.more", players.size() - shown), centre, cy + 2, DIM);
            cy += 12;
        }
        cy += 5;
        g.fill(x + PAD, cy, x + w - PAD, cy + 1, MenuSkin.BORDER);
        cy += 6;
        mine(mc, g, font, x + PAD, x + w - PAD, cy);
        text(g, font, footer, centre, cy + 13);
        g.pose().popPose();
    }

    private static String place(Minecraft mc) {
        if (mc.getSingleplayerServer() != null) {
            return mc.getSingleplayerServer().getWorldData().getLevelName();
        }
        return mc.getCurrentServer() != null && !mc.getCurrentServer().name.isBlank() ? mc.getCurrentServer().name : "Skyzer Adventure";
    }

    private static List<FormattedCharSequence> lines(Font font, Component text, int width) {
        return text == null || text.getString().isBlank() ? List.of() : new ArrayList<>(font.split((FormattedText) text, width));
    }

    private static int text(GuiGraphics g, Font font, List<FormattedCharSequence> lines, int centre, int y) {
        for (FormattedCharSequence l : lines) {
            g.drawCenteredString(font, l, centre, y, TEXT);
            y += 10;
        }
        return y;
    }

    private static void row(Minecraft mc, GuiGraphics g, Font font, PlayerInfo info, int x, int y) {
        boolean me = info.getProfile().getId().equals(mc.player.getUUID());
        g.fill(x, y, x + COLUMN, y + ROW - 1, me ? 0xFF1C2740 : 0x80141B2B);
        if (me) {
            g.fill(x, y, x + 2, y + ROW - 1, MenuSkin.DAWN);
        }
        PlayerFaceRenderer.draw(g, info.getSkinLocation(), x + 5, y + 2, 8);

        String ping = String.valueOf(info.getLatency());
        boolean solo = mc.isLocalServer() && me;
        int right = x + COLUMN - 5;
        if (!solo) {
            bars(g, right - 9, y + 2, info.getLatency());
            right -= 13;
            g.drawString(font, ping, right - font.width(ping), y + 2, DIM, false);
            right -= font.width(ping) + 5;
        }
        right = score(mc, g, font, info, right, y);
        Component name = mc.gui.getTabList().getNameForDisplay(info);
        boolean away = info.getGameMode() == GameType.SPECTATOR;
        List<FormattedCharSequence> cut = font.split(name, Math.max(20, right - (x + 17)));
        if (!cut.isEmpty()) {
            g.drawString(font, cut.get(0), x + 17, y + 2, away ? DIM : TEXT, false);
        }
    }

    /** L'objectif affiché dans la liste, s'il y en a un (emplacement 0 de Minecraft). */
    private static int score(Minecraft mc, GuiGraphics g, Font font, PlayerInfo info, int right, int y) {
        Scoreboard board = mc.level.getScoreboard();
        Objective o = board.getDisplayObjective(Scoreboard.DISPLAY_SLOT_LIST);
        if (o == null || info.getGameMode() == GameType.SPECTATOR) {
            return right;
        }
        String value = String.valueOf(board.getOrCreatePlayerScore(info.getProfile().getName(), o).getScore());
        g.drawString(font, value, right - font.width(value), y + 2, GOLD, false);
        return right - font.width(value) - 5;
    }

    private static void bars(GuiGraphics g, int x, int y, int latency) {
        int lit = latency < 0 ? 0 : latency < 100 ? 4 : latency < 200 ? 3 : latency < 400 ? 2 : 1;
        int color = lit >= 3 ? AURORA : lit == 2 ? GOLD : RED;
        for (int i = 0; i < 4; i++) {
            g.fill(x + i * 2 + i / 4, y + 6 - i * 2, x + i * 2 + 1, y + 8, i < lit ? color : 0xFF39445A);
        }
    }

    /** Ses propres chiffres : solde à gauche, Contrats et Messagers à droite. */
    private static void mine(Minecraft mc, GuiGraphics g, Font font, int left, int right, int y) {
        DebugSummary s = ClientDebugSummary.latest().orElse(null);
        if (s == null) {
            return;
        }
        if (s.balanceCents() >= 0) {
            Locale locale = mc.getLanguageManager().getSelected().startsWith("fr") ? Locale.FRANCE : Locale.US;
            g.drawString(font, Component.literal(Money.format(s.balanceCents(), locale)).withStyle(Style.EMPTY), left, y, GOLD, false);
        }
        if (s.contractsActive() >= 0) {
            Component c = Component.translatable("skyzer_beyond.screens.f3.contracts", s.contractsActive());
            g.drawString(font, c, right - font.width(c), y, TEXT, false);
        }
    }
}
