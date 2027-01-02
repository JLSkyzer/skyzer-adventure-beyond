package fr.eriniumgroup.skyzer.messenger.terminal;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.crew.CrewIndex;
import fr.eriniumgroup.skyzer.crew.CrewRight;
import fr.eriniumgroup.skyzer.messenger.MessengerService;
import fr.eriniumgroup.skyzer.messenger.OrderResult;
import fr.eriniumgroup.skyzer.messenger.ShipResult;
import fr.eriniumgroup.skyzer.shop.CartLine;
import fr.eriniumgroup.skyzer.shop.ShopCarts;
import fr.eriniumgroup.skyzer.shop.ShopConfig;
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
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.ItemStackHandler;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.UUID;
import java.util.function.Consumer;

import static fr.eriniumgroup.skyzer.shop.web.ComptoirHandlers.intIn;
import static fr.eriniumgroup.skyzer.shop.web.ComptoirHandlers.locale;
import static fr.eriniumgroup.skyzer.shop.web.ComptoirHandlers.now;
import static fr.eriniumgroup.skyzer.shop.web.ComptoirHandlers.str;
import static fr.eriniumgroup.skyzer.shop.web.ComptoirHandlers.text;

/**
 * Actions des pages des terminaux. Le terminal visé est toujours celui du menu ouvert par le serveur ({@link TerminalMenu}),
 * jamais une position ou un identifiant lus dans le payload. Le client n'envoie ni prix, ni frais, ni solde.
 */
public final class TerminalHandlers {

    public static final String ORDER = TerminalMenu.ORDER_SCREEN;
    public static final String SHIPPING = TerminalMenu.SHIPPING_SCREEN;
    private static final int MAX_QUANTITY = ComptoirHandlers.MAX_QUANTITY;
    /** Dernier statut envoyé à chaque joueur : un patch ne part que si quelque chose a changé. */
    private static final Map<UUID, String> LAST_STATUS = new HashMap<>();

    private TerminalHandlers() {}

    /** Contexte d'une action : joueur, menu, entité du terminal et payload. */
    private record Ctx(ServerPlayer p, TerminalMenu menu, AbstractTerminalBlockEntity be, JsonObject in) {}

    public static void register() {
        reg(ORDER, "query", c -> push(c, listState(c, c.in())));
        reg(ORDER, "product", c -> push(c, productState(c)));
        reg(ORDER, "cart_set", c -> {
            String id = str(c.in(), "id", 64);
            int count = intIn(c.in(), "count", 0, MAX_QUANTITY, 0);
            if (!id.isEmpty() && cartAccepts(c.p(), id)) {
                ShopCarts.set(c.p().getUUID(), id, count);
            }
            push(c, cartState(c, null, false));
        });
        reg(ORDER, "cart_clear", c -> {
            ShopCarts.clear(c.p().getUUID());
            push(c, cartState(c, null, false));
        });
        reg(ORDER, "buy_quote", c -> WebNet.patch(c.p(), ORDER, ComptoirHandlers.buyQuote(c.p(), c.in())));
        reg(ORDER, "checkout", c -> push(c, checkout(c)));
        reg(ORDER, "status", c -> push(c, withStatus(c, base(c, "status"))));
        reg(ORDER, "computer", c -> push(c, withStatus(c, computer(c))));
        reg(SHIPPING, "computer", c -> push(c, withStatus(c, computer(c))));
        reg(ORDER, "share", c -> push(c, withStatus(c, share(c))));
        reg(SHIPPING, "share", c -> push(c, withStatus(c, share(c))));
        reg(SHIPPING, "state", c -> push(c, shipState(c, null, false)));
        reg(SHIPPING, "status", c -> push(c, withStatus(c, base(c, "status"))));
        reg(SHIPPING, "ship", c -> push(c, ship(c)));
    }

    private static void reg(String screen, String action, Consumer<Ctx> body) {
        WebActionRouter.register(screen, action, (p, in) -> {
            if (!Guard.realPlayer(p) || !(p.containerMenu instanceof TerminalMenu m) || !m.webScreen().equals(screen) || !m.stillValid(p)) {
                return;
            }
            if (WebSessions.current(p).filter(screen::equals).isEmpty()) {
                return;
            }
            if (p.level().getBlockEntity(m.pos()) instanceof AbstractTerminalBlockEntity be) {
                body.accept(new Ctx(p, m, be, in));
            }
        });
    }

    private static void push(Ctx c, JsonObject state) {
        WebNet.push(c.p(), c.menu().webScreen(), state);
    }

    // --- droits et ouverture ---

    /** Le propriétaire utilise son terminal ; un terminal de commande public est ouvert à tous ; jamais un terminal d'autrui. */
    public static boolean mayUse(ServerPlayer p, AbstractTerminalBlockEntity be) {
        if (be instanceof fr.eriniumgroup.skyzer.messenger.auto.AbstractAutoTerminalBlockEntity auto) {
            return auto.canManage(p); // propriétaire ou staff
        }
        if (be.owner() == null) {
            return be.kind() == fr.eriniumgroup.skyzer.messenger.TerminalKind.ORDER;
        }
        return be.owner().equals(p.getUUID())
                || be.shared() && CrewIndex.sameCrew(be.owner(), p.getUUID()) && CrewIndex.can(p.getUUID(), CrewRight.WITHDRAW);
    }

    public static void open(ServerPlayer p, BlockPos pos, AbstractTerminalBlockEntity be) {
        if (!mayUse(p, be)) {
            p.displayClientMessage(Texts.tr("messenger.terminal.not_yours"), true);
            return;
        }
        if (be instanceof fr.eriniumgroup.skyzer.messenger.auto.AbstractAutoTerminalBlockEntity auto) {
            fr.eriniumgroup.skyzer.messenger.auto.AutoTerminalHandlers.open(p, pos, auto);
            return;
        }
        boolean shipping = be.kind() == fr.eriniumgroup.skyzer.messenger.TerminalKind.SHIPPING;
        boolean buffer = !be.isPublic();
        String screen = shipping ? SHIPPING : ORDER;
        JsonObject init = shipping ? shipStateFor(p, be, null, false) : listStateFor(p, be, new JsonObject());
        Component title = Component.translatable(shipping ? "block.skyzer_beyond.shipping_terminal" : "block.skyzer_beyond.terminal_commande");
        WebNet.openMenu(p, new SimpleMenuProvider((id, inv, pl) -> {
            TerminalMenu menu = new TerminalMenu(id, inv, pos, shipping, buffer, buffer ? be.buffer() : null,
                    !buffer ? null : p.getUUID().equals(be.owner()) ? be.upgrades() : new ShownItems(be.upgrades()));
            if (buffer) {
                menu.onUpgradeSync(be::pushCaps);
            }
            return menu;
        }, title), buf -> {
            buf.writeBlockPos(pos);
            buf.writeBoolean(shipping);
            buf.writeBoolean(buffer);
        }, screen, init, pos);
    }

    // --- terminal de commande ---

    private static JsonObject base(Ctx c, String view) {
        return baseFor(c.p(), c.be(), view);
    }

    private static JsonObject baseFor(ServerPlayer p, AbstractTerminalBlockEntity be, String view) {
        JsonObject o = ComptoirHandlers.base(p, view);
        o.addProperty("fee", MessengerService.get(p.server).quoteFee(be.terminalId()));
        o.addProperty("hasBuffer", !be.isPublic());
        o.addProperty("isOwner", p.getUUID().equals(be.owner()));
        o.addProperty("computer", be.allowComputer());
        o.addProperty("shared", be.shared());
        o.addProperty("inCrew", CrewIndex.of(p.getUUID()) != null);
        return o;
    }

    private static JsonObject computer(Ctx c) {
        if (c.p().getUUID().equals(c.be().owner()) && c.in().has("allow") && c.in().get("allow").isJsonPrimitive()
                && c.in().get("allow").getAsJsonPrimitive().isBoolean()) {
            c.be().setAllowComputer(c.in().get("allow").getAsBoolean());
        }
        return base(c, "status");
    }

    private static JsonObject share(Ctx c) {
        if (c.p().getUUID().equals(c.be().owner()) && c.in().get("allow") instanceof JsonPrimitive v && v.isBoolean()) {
            c.be().setShared(v.getAsBoolean());
        }
        return base(c, "status");
    }

    private static JsonObject withStatus(Ctx c, JsonObject o) {
        o.add("status", TerminalStatusJson.build(c.p().server, c.be().terminalId()));
        return o;
    }

    private static OptionalLong feeOf(ServerPlayer p, AbstractTerminalBlockEntity be) {
        long f = MessengerService.get(p.server).quoteFee(be.terminalId());
        return f < 0 ? OptionalLong.empty() : OptionalLong.of(f);
    }

    private static JsonObject listState(Ctx c, JsonObject in) {
        return listStateFor(c.p(), c.be(), in);
    }

    private static JsonObject listStateFor(ServerPlayer p, AbstractTerminalBlockEntity be, JsonObject in) {
        ShopService s = ShopService.get(p.server);
        ShopSort sort = switch (str(in, "sort", 16)) {
            case "price_asc" -> ShopSort.PRICE_ASC;
            case "price_desc" -> ShopSort.PRICE_DESC;
            case "trend" -> ShopSort.TREND;
            default -> ShopSort.NAME;
        };
        ShopQuery q = new ShopQuery(text(in, "text", 64), str(in, "category", 64), sort, intIn(in, "page", 0, 999, 0), false);
        JsonObject o = baseFor(p, be, "list");
        o.add("list", CatalogJson.page(s.query(p.getUUID(), q, locale(p)), s, p.getUUID(), locale(p), now(p), feeOf(p, be)));
        JsonObject qo = new JsonObject();
        qo.addProperty("text", q.text());
        qo.addProperty("category", q.category());
        qo.addProperty("sort", sort.name().toLowerCase(Locale.ROOT));
        o.add("query", qo);
        o.add("status", TerminalStatusJson.build(p.server, be.terminalId()));
        return o;
    }

    private static JsonObject productState(Ctx c) {
        ServerPlayer p = c.p();
        ShopService s = ShopService.get(p.server);
        Optional<Article> a = s.catalog().article(str(c.in(), "id", 64)).filter(x -> s.visibleTo(p.getUUID(), x));
        if (a.isEmpty()) {
            return listState(c, new JsonObject());
        }
        JsonObject o = base(c, "product");
        o.add("product", CatalogJson.product(a.get(), s, p.getUUID(), locale(p), now(p), feeOf(p, c.be())));
        return o;
    }

    private static boolean cartAccepts(ServerPlayer p, String id) {
        ShopService s = ShopService.get(p.server);
        return s.catalog().article(id).filter(Article::buyable).filter(x -> s.visibleTo(p.getUUID(), x)).isPresent()
                && (ShopCarts.get(p.getUUID()).size() < ShopConfig.maxCartLines()
                || ShopCarts.get(p.getUUID()).stream().anyMatch(l -> l.articleId().equals(id)));
    }

    private static JsonObject cartState(Ctx c, Component message, boolean ok) {
        ServerPlayer p = c.p();
        ShopService s = ShopService.get(p.server);
        List<CartLine> cart = ShopCarts.get(p.getUUID());
        long fee = MessengerService.get(p.server).quoteFee(c.be().terminalId());
        JsonObject o = base(c, "cart");
        JsonArray lines = new JsonArray();
        long items = 0;
        for (CartLine l : cart) {
            Optional<Article> a = s.catalog().article(l.articleId());
            if (a.isEmpty() || !a.get().buyable()) {
                continue;
            }
            JsonObject lo = CatalogJson.card(a.get(), s, p.getUUID(), locale(p), now(p));
            lo.addProperty("count", l.count());
            long cents = s.buyQuote(a.get(), l.count(), now(p));
            lo.addProperty("cents", cents);
            items += cents;
            lines.add(lo);
        }
        JsonObject cj = new JsonObject();
        cj.add("lines", lines);
        cj.addProperty("itemsCents", items);
        cj.addProperty("feeCents", Math.max(0, fee));
        cj.addProperty("totalCents", items + Math.max(0, fee));
        if (!cart.isEmpty() && fee >= 0) {
            s.quote(p.getUUID(), cart, fee).error().ifPresent(e -> cj.add("error", WebJson.text(e)));
        } else if (fee < 0) {
            cj.add("error", WebJson.text(Texts.tr("messenger.error.no_comptoir")));
        }
        o.add("cart", cj);
        message(o, message, ok);
        return withStatus(c, o);
    }

    private static void message(JsonObject o, Component message, boolean ok) {
        if (message != null) {
            JsonObject m = new JsonObject();
            m.addProperty("ok", ok);
            m.add("text", WebJson.text(message));
            o.add("message", m);
        }
    }

    private static JsonObject checkout(Ctx c) {
        List<CartLine> cart = ShopCarts.get(c.p().getUUID());
        if (cart.isEmpty()) {
            return cartState(c, Texts.tr("shop.error.empty"), false);
        }
        if (ComptoirHandlers.pricier(c.p(), c.in(), Math.max(0, MessengerService.get(c.p().server).quoteFee(c.be().terminalId())))) {
            return cartState(c, Texts.tr("shop.error.price_up"), false);
        }
        OrderResult r = MessengerService.get(c.p().server).placeOrder(c.be().terminalId(), c.p().getUUID(), cart);
        if (r.ok()) {
            ShopCarts.clear(c.p().getUUID());
        }
        return cartState(c, r.message(), r.ok());
    }

    // --- terminal d'expédition ---

    private static JsonObject shipState(Ctx c, Component message, boolean ok) {
        return shipStateFor(c.p(), c.be(), message, ok);
    }

    private static JsonObject shipStateFor(ServerPlayer p, AbstractTerminalBlockEntity be, Component message, boolean ok) {
        JsonObject o = baseFor(p, be, "ship");
        cargo(o, p, be);
        message(o, message, ok);
        o.add("status", TerminalStatusJson.build(p.server, be.terminalId()));
        return o;
    }

    /** Ce que le tampon contient, regroupé par article, avec une estimation de prix (celui du moment, non garanti). */
    private static void cargo(JsonObject out, ServerPlayer p, AbstractTerminalBlockEntity be) {
        ShopService s = ShopService.get(p.server);
        Map<String, JsonObject> byArticle = new LinkedHashMap<>();
        ItemStackHandler buf = be.buffer();
        for (int i = 0; i < buf.getSlots(); i++) {
            ItemStack st = buf.getStackInSlot(i);
            if (st.isEmpty()) {
                continue;
            }
            Optional<Article> a = s.buybackFor(p.getUUID(), st);
            if (a.isEmpty()) {
                continue;
            }
            long unit = s.buybackUnitPrice(a.get(), now(p));
            JsonObject lo = byArticle.computeIfAbsent(a.get().id(), k -> {
                JsonObject o = new JsonObject();
                o.addProperty("id", a.get().id());
                o.addProperty("name", a.get().name().resolve(locale(p)));
                o.add("item", WebJson.item(CatalogJson.stack(a.get())));
                o.addProperty("unit", unit);
                o.addProperty("count", 0);
                return o;
            });
            lo.addProperty("count", lo.get("count").getAsInt() + st.getCount());
        }
        long estimate = 0;
        JsonArray lines = new JsonArray();
        for (Map.Entry<String, JsonObject> e : byArticle.entrySet()) {
            Article a = s.catalog().article(e.getKey()).orElseThrow();
            int count = e.getValue().get("count").getAsInt(), max = Math.min(count, s.sellLeft(p.getUUID(), a).orElse(count));
            long total = s.buybackQuote(a, max, now(p));
            e.getValue().addProperty("max", max);
            e.getValue().addProperty("total", total);
            estimate += total;
            lines.add(e.getValue());
        }
        out.add("lines", lines);
        out.addProperty("estimate", estimate);
    }

    private static JsonObject ship(Ctx c) {
        if (!(c.be() instanceof ShippingTerminalBlockEntity be)) {
            return shipState(c, null, false);
        }
        ShipResult r = be.shipBuffer(c.p().getUUID());
        return shipState(c, r.message(), r.ok());
    }

    // --- statut : patch toutes les secondes, seulement s'il a changé ---

    /** Appelé chaque seconde : met à jour la page de chaque joueur qui a un terminal ouvert. */
    public static void tickStatus(MinecraftServer server) {
        List<UUID> seen = new ArrayList<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (!(p.containerMenu instanceof TerminalMenu m) || WebSessions.current(p).filter(m.webScreen()::equals).isEmpty()
                    || !(p.level().getBlockEntity(m.pos()) instanceof AbstractTerminalBlockEntity be)) {
                continue;
            }
            seen.add(p.getUUID());
            JsonObject patch = new JsonObject();
            patch.add("status", TerminalStatusJson.build(server, be.terminalId()));
            if (m.webScreen().equals(SHIPPING)) {
                cargo(patch, p, be);
            }
            String json = patch.toString();
            if (!json.equals(LAST_STATUS.get(p.getUUID()))) {
                LAST_STATUS.put(p.getUUID(), json);
                WebNet.patch(p, m.webScreen(), patch);
            }
        }
        LAST_STATUS.keySet().retainAll(seen);
    }

    /** Pour les tests : oublie les derniers statuts envoyés. */
    public static void resetForTests() {
        LAST_STATUS.clear();
    }
}
