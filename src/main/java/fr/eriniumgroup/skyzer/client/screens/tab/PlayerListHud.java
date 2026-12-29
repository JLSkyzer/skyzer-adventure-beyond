package fr.eriniumgroup.skyzer.client.screens.tab;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.systems.RenderSystem;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.client.screens.debug.ClientDebugSummary;
import fr.eriniumgroup.skyzer.client.screens.skin.MenuSkin;
import fr.eriniumgroup.skyzer.client.web.CrestImages;
import fr.eriniumgroup.skyzer.core.progress.SkyzerOrder;
import fr.eriniumgroup.skyzer.crew.Crest;
import fr.eriniumgroup.skyzer.economy.Money;
import fr.eriniumgroup.skyzer.mixin.client.PlayerTabOverlayAccessor;
import fr.eriniumgroup.skyzer.screens.ScreensClientConfig;
import fr.eriniumgroup.skyzer.screens.debug.DebugSummary;
import fr.eriniumgroup.skyzer.screens.tab.TabStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.level.GameType;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.Scoreboard;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * La liste des joueurs (touche Tab), en solo comme en ligne : l'état du serveur en haut, chaque joueur avec son Équipage et le
 * monde où il est, ses propres chiffres en bas. Avec Ctrl, la charge de chaque monde prend la place des joueurs. L'ordre, les
 * noms décorés, l'en-tête et le pied envoyés par le serveur restent les siens.
 */
public final class PlayerListHud {

    private static final int WIDTH = 330, COLUMN = 196, WORLD_COLUMN = 248, GAP = 6, PAD = 10, TOP = 10;
    private static final int TALL = 26, SHORT = 13, WORLD = 17;
    private static final int TEXT = 0xFFE8EEFC, DIM = 0xFF8B949E, GOLD = 0xFFFBBF24, MINT = 0xFF3EE6C4, RED = 0xFFEF4444;
    private static final int WELL = 0xFF0F1524, FAINT = 0xFF39445A;
    private static final int[] ORDER_COLORS = {0xFF3EE6C4, 0xFFFB923C, 0xFFA855F7};
    private static final String KEY = "skyzer_beyond.screens.tab.";
    /** Une teinte par famille de mondes ; les autres reçoivent la leur de leur nom. */
    private static final Map<String, Integer> WORLD_COLORS = Map.of("minecraft:overworld", 0xFF7FB069, "minecraft:the_nether", 0xFFEF6A4C,
            "minecraft:the_end", 0xFFC084FC, "skyzer_beyond:frozen_city", 0xFF7DD3FC, "skyzer_beyond:skyzer_moon", 0xFFFF9468,
            "ad_astra:moon", 0xFFCBD5E1, "ad_astra:mars", 0xFFE07A4F, "ad_astra:venus", 0xFFF2C14E, "ad_astra:glacio", 0xFF9BE7FF);
    private static final int[] OTHER_WORLDS = {0xFF5FA8D3, 0xFFD9A441, 0xFF4FB8A5, 0xFFD46A8C, 0xFFA8A15A, 0xFF9B7EDE};

    private static boolean broken;
    @Nullable
    private static TabStatus status;
    /** Posé par les scénarios de film, qui n'ont pas de clavier. */
    private static boolean worldsForced;
    /** Lignes passées à la molette, tant que la touche est tenue. */
    private static int scroll;

    private PlayerListHud() {}

    public static void receive(TabStatus s) {
        status = s;
    }

    public static void forget() {
        status = null;
    }

    public static void forceWorlds(boolean on) {
        worldsForced = on;
    }

    /** Nos listes remplacent celles de Minecraft et de Server Tab Info. */
    public static boolean enabled() {
        return !broken && ScreensClientConfig.get(ScreensClientConfig.ENABLED) && ScreensClientConfig.get(ScreensClientConfig.TAB_ENABLED);
    }

    /** Vrai pendant que la liste est montrée : les données sont alors demandées au serveur. */
    public static boolean showing() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && mc.level != null && enabled() && held(mc);
    }

    /**
     * La touche est lue aussi au clavier : tant que Ctrl est tenu, un autre mod qui a pris « Ctrl + Tab » reçoit l'appui à la
     * place de la liste.
     */
    private static boolean held(Minecraft mc) {
        InputConstants.Key key = mc.options.keyPlayerList.getKey();
        return mc.options.keyPlayerList.isDown() || mc.screen == null && Screen.hasControlDown() && key.getType() == InputConstants.Type.KEYSYM
                && key.getValue() > 0 && InputConstants.isKeyDown(mc.getWindow().getWindow(), key.getValue());
    }

    /** La molette fait défiler la liste au lieu de changer d'objet en main. */
    public static void onScroll(InputEvent.MouseScrollingEvent e) {
        if (Minecraft.getInstance().screen == null && showing()) {
            scroll -= (int) Math.signum(e.getScrollDelta()) * 3;
            e.setCanceled(true);
        }
    }

    /** Le calque de la liste est annoncé à chaque image, touche tenue ou non : le dessiner est notre choix. */
    public static void onOverlay(RenderGuiOverlayEvent.Pre e) {
        if (!e.getOverlay().id().equals(VanillaGuiOverlay.PLAYER_LIST.id())) {
            return;
        }
        if (!showing()) {
            scroll = 0;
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

    // ---------------------------------------------------------------- mise en page

    private static void draw(Minecraft mc, GuiGraphics g) {
        Font font = mc.font;
        PlayerTabOverlayAccessor list = (PlayerTabOverlayAccessor) mc.gui.getTabList();
        List<PlayerInfo> players = list.skyzer$players();
        TabStatus s = status;
        boolean load = s != null && s.tickMs() >= 0;
        boolean worlds = load && (worldsForced || Screen.hasControlDown());

        int widest = g.guiWidth() - 24 - 2 * PAD;
        int header = lines(font, list.skyzer$header(), WIDTH).size(), footer = lines(font, list.skyzer$footer(), WIDTH).size();
        int fixed = 56 + (header + footer) * 10 + 46;
        int room = Math.max(SHORT, g.guiHeight() - TOP - 44 - fixed);
        // peu de monde : de grandes lignes ; beaucoup : des petites, puis des colonnes
        int rowHeight = players.size() * TALL <= room ? TALL : SHORT;
        int perColumn = Math.max(1, room / rowHeight);
        int columns = Math.max(1, Math.min((players.size() + perColumn - 1) / perColumn, Math.max(1, (widest + GAP) / (COLUMN + GAP))));
        int inner = Math.min(widest, Math.max(WIDTH, columns * COLUMN + (columns - 1) * GAP));
        int column = (inner - (columns - 1) * GAP) / columns;
        int rows = Math.min(perColumn, (players.size() + columns - 1) / columns), shown = Math.min(players.size(), rows * columns);
        int worldColumns = worlds && s.worlds().size() * WORLD > room && widest >= WIDTH + 100 ? 2 : 1;
        if (worldColumns == 2) {
            inner = Math.max(inner, Math.min(widest, 2 * WORLD_COLUMN + GAP));
        }
        int worldRows = worlds ? Math.min((s.worlds().size() + worldColumns - 1) / worldColumns, Math.max(1, room / WORLD)) : 0;
        int body = worlds ? worldRows * WORLD : rows * rowHeight;
        int total = worlds ? s.worlds().size() : players.size(), page = worlds ? Math.min(total, worldRows * worldColumns) : shown, hidden = total - page;
        int first = scroll = Math.max(0, Math.min(scroll, hidden));

        int w = inner + 2 * PAD, x = (g.guiWidth() - w) / 2, y = TOP, left = x + PAD, right = x + w - PAD, centre = x + w / 2;
        g.pose().pushPose();
        g.pose().translate(0, 0, 200);
        MenuSkin.box(g, x, y, w, fixed + body + (hidden > 0 ? 11 : 0), 0xEB0B0F1A, MenuSkin.BORDER, true);
        MenuSkin.title(g, Component.literal(font.plainSubstrByWidth(place(mc), inner - 40)), centre, y + 10);
        int cy = summary(mc, g, font, s, players.size(), left, y + 27, inner);
        cy = text(g, font, lines(font, list.skyzer$header(), WIDTH), centre, cy);
        if (worlds) {
            worlds(g, font, s, players, left, inner, cy, worldRows, worldColumns, first);
        } else {
            Map<UUID, TabStatus.Player> known = new HashMap<>();
            if (s != null) {
                s.players().forEach(p -> known.put(p.id(), p));
            }
            for (int i = 0; i < shown; i++) {
                PlayerInfo info = players.get(first + i);
                row(mc, g, font, info, known.get(info.getProfile().getId()), left + i / rows * (column + GAP), cy + i % rows * rowHeight,
                        column, rowHeight == TALL);
            }
        }
        cy += body;
        if (hidden > 0) {
            g.drawCenteredString(font, Component.translatable(KEY + "more", first + 1, first + page, total), centre, cy + 2, DIM);
            cy += 11;
        }
        g.fill(left, cy + 4, right, cy + 5, MenuSkin.BORDER);
        cy = mine(mc, g, font, left, right, cy + 10);
        if (load) {
            g.drawCenteredString(font, Component.translatable(KEY + (worlds ? "hint_back" : "hint")), centre, cy, 0xFF5C6878);
        }
        text(g, font, lines(font, list.skyzer$footer(), WIDTH), centre, cy + 11);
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

    // ---------------------------------------------------------------- état du serveur

    /** Joueurs, jour et heure, TPS, ping : quatre cases. */
    private static int summary(Minecraft mc, GuiGraphics g, Font font, @Nullable TabStatus s, int online, int left, int y, int inner) {
        int gap = 5, w = (inner - 3 * gap) / 4;
        String players = s == null ? String.valueOf(online) : online + " / " + s.maxPlayers();
        cell(g, font, left, y, w, players, Component.translatable(KEY + "players"), TEXT);
        long time = mc.level.getDayTime();
        int minutes = (int) ((time + 6000) % 24000 * 60 / 1000);
        cell(g, font, left + w + gap, y, w, String.format(Locale.ROOT, "%02d:%02d", minutes / 60, minutes % 60),
                Component.translatable(KEY + "day", time / 24000 + 1), minutes >= 6 * 60 && minutes < 19 * 60 ? GOLD : 0xFF9DB4FF);
        boolean load = s != null && s.tickMs() >= 0;
        cell(g, font, left + 2 * (w + gap), y, w, load ? decimal(TabStatus.tps(s.tickMs())) : "-", load ? Component.translatable(KEY + "tps", decimal(s.tickMs())) : Component.literal("TPS"),
                load ? loadColor(s.tickMs()) : DIM);
        if (load) {
            bar(g, left + 2 * (w + gap) + 1, y + 23, w - 2, 1, s.tickMs());
        }
        PlayerInfo me = mc.getConnection() == null ? null : mc.getConnection().getPlayerInfo(mc.player.getUUID());
        boolean local = mc.isLocalServer();
        int ping = me == null ? 0 : me.getLatency();
        cell(g, font, left + 3 * (w + gap), y, w, local ? I18n.get(KEY + "solo") : ping + " ms", Component.translatable(KEY + "ping"),
                local ? DIM : pingColor(ping));
        return y + 29;
    }

    private static void cell(GuiGraphics g, Font font, int x, int y, int w, String value, Component label, int color) {
        g.fill(x, y, x + w, y + 25, WELL);
        g.renderOutline(x, y, w, 25, 0xFF1E283C);
        g.drawCenteredString(font, value, x + w / 2, y + 4, color);
        g.drawCenteredString(font, label, x + w / 2, y + 14, DIM);
    }

    private static String decimal(float v) {
        return String.format(Minecraft.getInstance().getLanguageManager().getSelected().startsWith("fr") ? Locale.FRANCE : Locale.US, "%.1f", v);
    }

    private static int loadColor(float ms) {
        return ms < 35 ? MINT : ms <= TabStatus.TICK_BUDGET ? GOLD : RED;
    }

    private static int pingColor(int ms) {
        return ms < 200 ? MINT : ms < 400 ? GOLD : RED;
    }

    /** Part des 50 ms d'un tour déjà prises. */
    private static void bar(GuiGraphics g, int x, int y, int w, int h, float ms) {
        g.fill(x, y, x + w, y + h, 0xFF1E283C);
        g.fill(x, y, x + Math.max(1, Math.round(w * Math.min(1, ms / TabStatus.TICK_BUDGET))), y + h, loadColor(ms));
    }

    // ---------------------------------------------------------------- mondes

    /** Un monde par ligne : son nom, qui y est, la durée de son tour, ses TPS ; le trait du bas est la part des 50 ms déjà prise. */
    private static void worlds(GuiGraphics g, Font font, TabStatus s, List<PlayerInfo> infos, int left, int inner, int top, int rows, int columns, int first) {
        int width = (inner - (columns - 1) * GAP) / columns;
        for (int i = 0; i < Math.min(s.worlds().size() - first, rows * columns); i++) {
            TabStatus.World w = s.worlds().get(first + i);
            int x = left + i / rows * (width + GAP), y = top + i % rows * WORLD, right = x + width;
            g.fill(x, y, right, y + WORLD - 1, 0x80141B2B);
            bar(g, x, y + WORLD - 2, width, 1, w.tickMs());
            String tps = decimal(TabStatus.tps(w.tickMs())), ms = decimal(w.tickMs()) + " ms";
            g.drawString(font, tps, right - 5 - font.width(tps), y + 4, loadColor(w.tickMs()), false);
            g.drawString(font, ms, right - 33 - font.width(ms), y + 4, DIM, false);
            String name = font.plainSubstrByWidth(worldName(w.id()), right - 80 - x - 14);
            MenuSkin.diamond(g, x + 7, y + 7, 2, worldColor(w.id()));
            g.drawString(font, name, x + 14, y + 4, TEXT, false);
            int face = x + 20 + font.width(name);
            for (TabStatus.Player p : s.players()) {
                PlayerInfo info = !p.dimension().equals(w.id()) || face + 8 > right - 82 ? null
                        : infos.stream().filter(k -> k.getProfile().getId().equals(p.id())).findFirst().orElse(null);
                if (info != null) {
                    PlayerFaceRenderer.draw(g, info.getSkinLocation(), face, y + 4, 8);
                    face += 10;
                }
            }
        }
    }

    static String worldName(ResourceLocation id) {
        String key = "skyzer_beyond.dimension." + id.getNamespace() + "." + id.getPath().replace('/', '.');
        if (I18n.exists(key)) {
            return I18n.get(key);
        }
        // monde d'un mod inconnu : « the_lost_world » devient « The lost world »
        String s = id.getPath().substring(id.getPath().lastIndexOf('/') + 1).replace('_', ' ');
        return s.isEmpty() ? id.toString() : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    private static int worldColor(ResourceLocation id) {
        String name = id.toString();
        Integer own = WORLD_COLORS.get(name.endsWith("_orbit") ? name.substring(0, name.length() - 6) : name);
        return own != null ? own : OTHER_WORLDS[Math.floorMod(name.hashCode(), OTHER_WORLDS.length)];
    }

    // ---------------------------------------------------------------- joueurs

    private static void row(Minecraft mc, GuiGraphics g, Font font, PlayerInfo info, @Nullable TabStatus.Player p, int x, int y, int w,
                            boolean tall) {
        boolean me = info.getProfile().getId().equals(mc.player.getUUID());
        int h = (tall ? TALL : SHORT) - 1, line = y + (tall ? 4 : 2);
        g.fill(x, y, x + w, y + h, me ? 0xFF1C2740 : 0x80141B2B);
        if (me) {
            g.fill(x, y, x + 2, y + h, MenuSkin.DAWN);
        }
        int face = tall ? 16 : 8;
        PlayerFaceRenderer.draw(g, info.getSkinLocation(), x + 6, y + (h - face) / 2 + (tall ? 1 : 0), face);
        int from = x + 6 + face + 6, right = x + w - 6;

        if (!(mc.isLocalServer() && me)) {
            String ping = String.valueOf(info.getLatency());
            bars(g, right - 8, line, info.getLatency());
            g.drawString(font, ping, right - 12 - font.width(ping), line, DIM, false);
            right -= 17 + font.width(ping);
        }
        right = score(mc, g, font, info, right, line);
        if (tall && p != null && p.crest() != null) {
            crest(g, p.crest(), from, y + 4, 17);
            from += 22;
        }
        // le nom décoré par le serveur porte souvent déjà l'étiquette
        if (p != null && !p.crew().isEmpty() && !mc.gui.getTabList().getNameForDisplay(info).getString().contains("[" + p.crew() + "]")) {
            String tag = "[" + p.crew() + "] ";
            g.drawString(font, tag, from, line, 0xFF000000 | p.color(), false);
            int name = from + font.width(tag);
            name(mc, g, font, info, name, line, right);
        } else {
            name(mc, g, font, info, from, line, right);
        }
        if (p == null) {
            return;
        }
        if (tall) {
            MenuSkin.diamond(g, from + 2, y + 17, 2, worldColor(p.dimension()));
            g.drawString(font, worldName(p.dimension()), from + 9, y + 14, DIM, false);
            String level = I18n.get(KEY + "level", p.level());
            int end = x + w - 6 - font.width(level);
            g.drawString(font, level, end, y + 14, 0xFFA3E635, false);
            if (p.hours() > 0 && w > COLUMN) {
                String hours = I18n.get(KEY + "hours", p.hours());
                g.drawString(font, hours, end - 12 - font.width(hours), y + 14, DIM, false);
            }
        }
    }

    private static void name(Minecraft mc, GuiGraphics g, Font font, PlayerInfo info, int x, int y, int right) {
        Component name = mc.gui.getTabList().getNameForDisplay(info);
        List<FormattedCharSequence> cut = font.split(name, Math.max(20, right - x - 4));
        if (!cut.isEmpty()) {
            g.drawString(font, cut.get(0), x, y, info.getGameMode() == GameType.SPECTATOR ? DIM : TEXT, false);
        }
    }

    private static void crest(GuiGraphics g, Crest crest, int x, int y, int size) {
        RenderSystem.enableBlend();
        g.blit(CrestImages.texture(crest), x, y, size, size, 0, 0, 64, 64, 64, 64);
    }

    /** L'objectif affiché dans la liste, s'il y en a un (emplacement 0 de Minecraft). */
    private static int score(Minecraft mc, GuiGraphics g, Font font, PlayerInfo info, int right, int y) {
        Scoreboard board = mc.level.getScoreboard();
        Objective o = board.getDisplayObjective(Scoreboard.DISPLAY_SLOT_LIST);
        if (o == null || info.getGameMode() == GameType.SPECTATOR) {
            return right;
        }
        String value = String.valueOf(board.getOrCreatePlayerScore(info.getProfile().getName(), o).getScore());
        g.drawString(font, value, right - font.width(value), y, GOLD, false);
        return right - font.width(value) - 5;
    }

    private static void bars(GuiGraphics g, int x, int y, int latency) {
        int lit = latency < 0 ? 0 : latency < 100 ? 4 : latency < 200 ? 3 : latency < 400 ? 2 : 1;
        for (int i = 0; i < 4; i++) {
            g.fill(x + i * 2, y + 6 - i * 2, x + i * 2 + 1, y + 8, i < lit ? pingColor(latency) : FAINT);
        }
    }

    // ---------------------------------------------------------------- ses propres chiffres

    /** Solde, Contrats et Messagers, puis la réputation auprès de chaque Ordre. */
    private static int mine(Minecraft mc, GuiGraphics g, Font font, int left, int right, int y) {
        DebugSummary s = ClientDebugSummary.latest().orElse(null);
        if (s == null) {
            return y + 24;
        }
        if (s.balanceCents() >= 0) {
            Locale locale = mc.getLanguageManager().getSelected().startsWith("fr") ? Locale.FRANCE : Locale.US;
            g.drawString(font, Money.format(s.balanceCents(), locale), left, y, GOLD, false);
        }
        int end = right;
        if (s.messengersInFlight() >= 0) {
            Component c = Component.translatable(KEY + "messengers", s.messengersInFlight());
            g.drawString(font, c, end - font.width(c), y, TEXT, false);
            end -= font.width(c) + 14;
        }
        if (s.contractsActive() >= 0) {
            Component c = Component.translatable("skyzer_beyond.screens.f3.contracts", s.contractsActive());
            g.drawString(font, c, end - font.width(c), y, TEXT, false);
        }
        SkyzerOrder[] orders = SkyzerOrder.values();
        int n = Math.min(orders.length, s.tiers().length), third = (right - left) / Math.max(1, n);
        for (int i = 0; i < n; i++) {
            Component c = Component.translatable("skyzer_beyond.screens.f3.reputation",
                    Component.translatable("skyzer_beyond.screens.f3.order." + orders[i].id()), s.tiers()[i]);
            int color = ORDER_COLORS[i % ORDER_COLORS.length];
            int at = i == 0 ? left : i == n - 1 ? right - font.width(c) - 8 : left + i * third + (third - font.width(c)) / 2 - 4;
            MenuSkin.diamond(g, at + 2, y + 15, 2, color);
            g.drawString(font, c, at + 8, y + 12, DIM, false);
        }
        return y + 25;
    }
}
