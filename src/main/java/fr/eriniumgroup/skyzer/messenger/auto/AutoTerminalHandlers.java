package fr.eriniumgroup.skyzer.messenger.auto;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.messenger.terminal.TerminalStatusJson;
import fr.eriniumgroup.skyzer.shop.CartLine;
import fr.eriniumgroup.skyzer.shop.ShopService;
import fr.eriniumgroup.skyzer.shop.catalog.Article;
import fr.eriniumgroup.skyzer.shop.catalog.ShopQuery;
import fr.eriniumgroup.skyzer.shop.catalog.ShopSort;
import fr.eriniumgroup.skyzer.shop.web.CatalogJson;
import fr.eriniumgroup.skyzer.shop.web.ComptoirHandlers;
import fr.eriniumgroup.skyzer.web.WebActionRouter;
import fr.eriniumgroup.skyzer.web.WebJson;
import fr.eriniumgroup.skyzer.web.WebNet;
import fr.eriniumgroup.skyzer.web.WebSessions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.UUID;
import java.util.function.BiConsumer;

/**
 * Actions des pages des terminaux automatiques. Le terminal visé est celui du menu ouvert par le serveur ; seuls le
 * propriétaire et le staff agissent ; tout réglage reçu est revérifié (bornes, faces, articles).
 */
public final class AutoTerminalHandlers {

    private static final Map<UUID, JsonObject> LAST = new HashMap<>();
    private static final String[] LIVE = {"status", "energy", "capacity", "pending", "free", "queue", "flights", "fee",
            "lastSale"};

    private AutoTerminalHandlers() {}

    public static void register() {
        for (String screen : new String[]{AutoTerminalMenu.ORDER_SCREEN, AutoTerminalMenu.SHIPPING_SCREEN}) {
            reg(screen, "settings_load", (c, in) -> push(c, full(c.p(), c.be())));
            reg(screen, "settings_save", (c, in) -> {
                boolean ok = save(c.p(), c.be(), in);
                JsonObject o = full(c.p(), c.be());
                message(o, Component.translatable("skyzer_beyond.messenger.auto." + (ok ? "saved" : "invalid")), ok);
                push(c, o);
            });
            reg(screen, "status", (c, in) -> push(c, live(c.p(), c.be())));
        }
        reg(AutoTerminalMenu.ORDER_SCREEN, "catalog_query", (c, in) -> push(c, catalog(c.p(), c.be(), in)));
    }

    private record Ctx(ServerPlayer p, AutoTerminalMenu menu, AbstractAutoTerminalBlockEntity be) {}

    private static void reg(String screen, String action, BiConsumer<Ctx, JsonObject> body) {
        WebActionRouter.register(screen, action, (p, in) -> {
            if (!Guard.realPlayer(p) || !(p.containerMenu instanceof AutoTerminalMenu m) || !m.webScreen().equals(screen)
                    || !m.stillValid(p) || WebSessions.current(p).filter(screen::equals).isEmpty()) {
                return;
            }
            if (p.level().getBlockEntity(m.pos()) instanceof AbstractAutoTerminalBlockEntity be && be.canManage(p)) {
                body.accept(new Ctx(p, m, be), in);
            }
        });
    }

    private static void push(Ctx c, JsonObject o) {
        remember(c.p(), c.be());
        WebNet.push(c.p(), c.menu().webScreen(), o);
    }

    public static void open(ServerPlayer p, BlockPos pos, AbstractAutoTerminalBlockEntity be) {
        boolean shipping = be instanceof AutoShippingTerminalBlockEntity;
        String screen = shipping ? AutoTerminalMenu.SHIPPING_SCREEN : AutoTerminalMenu.ORDER_SCREEN;
        JsonObject init = full(p, be);
        remember(p, be);
        Component title = Component.translatable("block.skyzer_beyond." + screen);
        WebNet.openMenu(p, new SimpleMenuProvider((id, inv, pl) -> {
            AutoTerminalMenu menu = new AutoTerminalMenu(id, inv, pos, shipping, be.buffer(), be.upgrades());
            menu.onUpgradeSync(be::pushCaps);
            return menu;
        }, title), buf -> {
            buf.writeBlockPos(pos);
            buf.writeBoolean(shipping);
        }, screen, init, pos);
    }

    // --- état ---

    private static JsonObject live(ServerPlayer p, AbstractAutoTerminalBlockEntity be) {
        JsonObject o = TerminalStatusJson.build(p.server, be.terminalId());
        o.addProperty("view", "live");
        o.addProperty("status", be.status().name().toLowerCase(Locale.ROOT));
        o.addProperty("energy", be.energy().getEnergyStored());
        o.addProperty("capacity", be.energy().getMaxEnergyStored());
        o.addProperty("pending", be instanceof AutoOrderTerminalBlockEntity a ? a.pendingTriggers() : 0);
        o.addProperty("lastSale", be instanceof AutoShippingTerminalBlockEntity s ? s.lastSaleCents() : 0L);
        return o;
    }

    private static JsonObject full(ServerPlayer p, AbstractAutoTerminalBlockEntity be) {
        JsonObject o = live(p, be);
        o.addProperty("view", "settings");
        o.addProperty("balance", ComptoirHandlers.base(p, "settings").get("balance").getAsLong());
        o.addProperty("isOwner", p.getUUID().equals(be.owner()));
        o.addProperty("ownerName", be.ownerName());
        o.add("settings", settingsJson(p, be));
        return o;
    }

    private static JsonObject settingsJson(ServerPlayer p, AbstractAutoTerminalBlockEntity be) {
        JsonObject o = new JsonObject();
        if (be instanceof AutoShippingTerminalBlockEntity t) {
            AutoShippingSettings s = t.settings();
            o.addProperty("mode", s.mode().getSerializedName());
            o.addProperty("threshold", s.threshold());
            o.addProperty("inputFace", s.inputFace().getSerializedName());
            o.addProperty("allowComputer", s.allowComputer());
            return o;
        }
        AutoOrderSettings s = ((AutoOrderTerminalBlockEntity) be).settings();
        ShopService shop = ShopService.get(p.server);
        JsonArray lines = new JsonArray();
        for (CartLine l : s.lines()) {
            JsonObject lo = new JsonObject();
            lo.addProperty("id", l.articleId());
            lo.addProperty("count", l.count());
            shop.catalog().article(l.articleId()).ifPresent(a -> {
                lo.addProperty("name", a.name().resolve(ComptoirHandlers.locale(p)));
                lo.add("item", WebJson.item(CatalogJson.stack(a)));
            });
            lines.add(lo);
        }
        o.add("lines", lines);
        o.addProperty("trigger", s.trigger().getSerializedName());
        o.addProperty("threshold", s.threshold());
        o.addProperty("outputFace", s.outputFace().getSerializedName());
        o.addProperty("allowComputer", s.allowComputer());
        return o;
    }

    private static JsonObject catalog(ServerPlayer p, AbstractAutoTerminalBlockEntity be, JsonObject in) {
        ShopService s = ShopService.get(p.server);
        ShopQuery q = new ShopQuery(ComptoirHandlers.text(in, "text", 64), "", ShopSort.NAME,
                ComptoirHandlers.intIn(in, "page", 0, 999, 0), false);
        JsonObject o = live(p, be);
        o.addProperty("view", "add");
        o.add("list", CatalogJson.page(s.query(p.getUUID(), q, ComptoirHandlers.locale(p)), s, p.getUUID(),
                ComptoirHandlers.locale(p), ComptoirHandlers.now(p), OptionalLong.empty()));
        return o;
    }

    private static void message(JsonObject o, Component message, boolean ok) {
        JsonObject m = new JsonObject();
        m.addProperty("ok", ok);
        m.add("text", WebJson.text(message));
        o.add("message", m);
    }

    // --- réglages reçus ---

    /** Applique les réglages reçus d'une page. Faux : refusés en entier (droit, forme, bornes, face ou article). */
    public static boolean save(ServerPlayer p, AbstractAutoTerminalBlockEntity be, JsonObject in) {
        if (!be.canManage(p)) {
            return false;
        }
        Integer threshold = integer(in.get("threshold"), 1, AutoOrderSettings.MAX_THRESHOLD);
        boolean allow = in.has("allowComputer") && in.get("allowComputer").isJsonPrimitive()
                && in.get("allowComputer").getAsJsonPrimitive().isBoolean() && in.get("allowComputer").getAsBoolean();
        if (threshold == null) {
            return false;
        }
        if (be instanceof AutoShippingTerminalBlockEntity t) {
            ShippingMode mode = named(ShippingMode.values(), word(in.get("mode")));
            Direction face = Direction.byName(word(in.get("inputFace")));
            return mode != null && face != null
                    && t.applySettings(p, new AutoShippingSettings(mode, threshold, face, allow));
        }
        AutoOrderTerminalBlockEntity t = (AutoOrderTerminalBlockEntity) be;
        AutoTriggerMode trigger = named(AutoTriggerMode.values(), word(in.get("trigger")));
        Direction face = Direction.byName(word(in.get("outputFace")));
        Optional<List<CartLine>> lines = lines(p, in.get("lines"));
        return trigger != null && face != null && lines.isPresent()
                && t.applySettings(p, new AutoOrderSettings(lines.get(), trigger, threshold, face, allow));
    }

    private static Optional<List<CartLine>> lines(ServerPlayer p, JsonElement e) {
        if (e == null || !e.isJsonArray() || e.getAsJsonArray().size() > AutoOrderSettings.MAX_LINES) {
            return Optional.empty();
        }
        ShopService shop = ShopService.get(p.server);
        List<CartLine> out = new ArrayList<>();
        for (JsonElement l : e.getAsJsonArray()) {
            if (!l.isJsonObject()) {
                return Optional.empty();
            }
            String id = word(l.getAsJsonObject().get("id"));
            Integer count = integer(l.getAsJsonObject().get("count"), 1, AutoOrderSettings.MAX_COUNT);
            if (count == null || shop.catalog().article(id).filter(Article::buyable).isEmpty()) {
                return Optional.empty();
            }
            out.add(new CartLine(id, count));
        }
        return Optional.of(out);
    }

    private static String word(JsonElement e) {
        return e != null && e.isJsonPrimitive() && e.getAsJsonPrimitive().isString() && e.getAsString().length() <= 64
                ? e.getAsString() : "";
    }

    private static Integer integer(JsonElement e, int min, int max) {
        if (e == null || !e.isJsonPrimitive() || !e.getAsJsonPrimitive().isNumber()) {
            return null;
        }
        double d = e.getAsDouble();
        return d == Math.floor(d) && d >= min && d <= max ? (int) d : null;
    }

    private static <E extends net.minecraft.util.StringRepresentable> E named(E[] values, String name) {
        for (E v : values) {
            if (v.getSerializedName().equals(name)) {
                return v;
            }
        }
        return null;
    }

    // --- patch : seulement les champs qui ont changé ---

    /** Retient l'état que la page vient de recevoir. */
    public static void remember(ServerPlayer p, AbstractAutoTerminalBlockEntity be) {
        LAST.put(p.getUUID(), live(p, be));
    }

    /** Champs changés depuis le dernier envoi à ce joueur ; vide s'il n'y a rien à dire. */
    public static Optional<JsonObject> patchFor(ServerPlayer p, AbstractAutoTerminalBlockEntity be) {
        JsonObject now = live(p, be);
        JsonObject before = LAST.put(p.getUUID(), now);
        JsonObject patch = new JsonObject();
        for (String k : LIVE) {
            if (now.has(k) && (before == null || !now.get(k).equals(before.get(k)))) {
                patch.add(k, now.get(k));
            }
        }
        return patch.size() == 0 ? Optional.empty() : Optional.of(patch);
    }

    public static void tickStatus(MinecraftServer server) {
        List<UUID> seen = new ArrayList<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p.containerMenu instanceof AutoTerminalMenu m
                    && WebSessions.current(p).filter(m.webScreen()::equals).isPresent()
                    && p.level().getBlockEntity(m.pos()) instanceof AbstractAutoTerminalBlockEntity be) {
                seen.add(p.getUUID());
                patchFor(p, be).ifPresent(patch -> WebNet.patch(p, m.webScreen(), patch));
            }
        }
        LAST.keySet().retainAll(seen);
    }
}
