package fr.eriniumgroup.skyzer.shop.web;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import fr.eriniumgroup.skyzer.chronicles.objective.QuestEvent;
import fr.eriniumgroup.skyzer.chronicles.tracking.QuestEvents;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.economy.EconomyService;
import fr.eriniumgroup.skyzer.shop.CartLine;
import fr.eriniumgroup.skyzer.shop.OrderChannel;
import fr.eriniumgroup.skyzer.shop.OrderRecord;
import fr.eriniumgroup.skyzer.shop.PlayerInventorySink;
import fr.eriniumgroup.skyzer.shop.PurchaseResult;
import fr.eriniumgroup.skyzer.shop.Quote;
import fr.eriniumgroup.skyzer.shop.SaleResult;
import fr.eriniumgroup.skyzer.shop.ShopCarts;
import fr.eriniumgroup.skyzer.shop.ShopContent;
import fr.eriniumgroup.skyzer.shop.ShopService;
import fr.eriniumgroup.skyzer.shop.catalog.Article;
import fr.eriniumgroup.skyzer.shop.catalog.Category;
import fr.eriniumgroup.skyzer.shop.catalog.ShopQuery;
import fr.eriniumgroup.skyzer.shop.catalog.ShopSort;
import fr.eriniumgroup.skyzer.web.WebActionRouter;
import fr.eriniumgroup.skyzer.web.WebJson;
import fr.eriniumgroup.skyzer.web.WebNet;
import fr.eriniumgroup.skyzer.web.WebSessions;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;

/**
 * Actions de la page du Comptoir (achat et vente directs). Le Comptoir visé est toujours {@code WebSessions.pos(p)}
 * (celui que le serveur a ouvert), jamais une position lue dans le payload ; le client n'envoie ni prix ni solde.
 * Chaque réponse est un état complet (en-tête : solde, nombre de lignes du panier, catégories ; plus la vue demandée).
 */
public final class ComptoirHandlers {

    public static final String SCREEN = "comptoir";
    public static final int MAX_QUANTITY = 4096;
    private static final int MAX_SELL_LINES = 64;

    private ComptoirHandlers() {}

    public static void register() {
        WebActionRouter.register(SCREEN, "query", (p, in) -> at(p, pos -> push(p, listState(p, in))));
        WebActionRouter.register(SCREEN, "product", (p, in) -> at(p, pos -> push(p, productState(p, in))));
        WebActionRouter.register(SCREEN, "cart_set", (p, in) -> at(p, pos -> {
            String id = str(in, "id", 64);
            int count = intIn(in, "count", 0, MAX_QUANTITY, 0);
            if (!id.isEmpty() && cartAccepts(p, id)) {
                ShopCarts.set(p.getUUID(), id, count);
            }
            push(p, cartState(p, null, false));
        }));
        WebActionRouter.register(SCREEN, "cart_clear", (p, in) -> at(p, pos -> {
            ShopCarts.clear(p.getUUID());
            push(p, cartState(p, null, false));
        }));
        WebActionRouter.register(SCREEN, "checkout", (p, in) -> at(p, pos -> push(p, checkout(p, in))));
        WebActionRouter.register(SCREEN, "sell_list", (p, in) -> at(p, pos -> push(p, sellState(p, null, false))));
        WebActionRouter.register(SCREEN, "sell_quote", (p, in) -> at(p, pos -> {
            ShopService s = ShopService.get(p.server);
            String id = str(in, "id", 64);
            int count = intIn(in, "count", 1, MAX_QUANTITY, 1);
            s.catalog().article(id).filter(a -> s.visibleTo(p.getUUID(), a)).ifPresent(a -> {
                JsonObject q = new JsonObject();
                q.addProperty("id", id);
                q.addProperty("count", count);
                q.addProperty("cents", s.buybackQuote(a, count, now(p)));
                JsonObject o = new JsonObject();
                o.add("quote", q);
                WebNet.patch(p, SCREEN, o);
            });
        }));
        WebActionRouter.register(SCREEN, "buy_quote", (p, in) -> at(p, pos -> WebNet.patch(p, SCREEN, buyQuote(p, in))));
        WebActionRouter.register(SCREEN, "sell", (p, in) -> at(p, pos -> push(p, sell(p, in))));
        WebActionRouter.register(SCREEN, "orders", (p, in) -> at(p, pos -> push(p, ordersState(p, intIn(in, "page", 0, 999, 0)))));
    }

    /** Ouverture : état complet de la liste des articles (onglet Acheter, première page). */
    public static void open(ServerPlayer p, BlockPos pos) {
        WebNet.open(p, SCREEN, listState(p, new JsonObject()), pos);
    }

    /** Joueur réel, Comptoir ouvert par lui, bloc toujours là, à moins de 8 blocs : sinon l'action est ignorée. */
    private static void at(ServerPlayer p, java.util.function.Consumer<BlockPos> action) {
        if (!Guard.realPlayer(p)) {
            return;
        }
        Optional<BlockPos> pos = WebSessions.pos(p);
        if (pos.isEmpty() || !p.level().getBlockState(pos.get()).is(ShopContent.COMPTOIR.get()) || !Guard.near(p, pos.get(), 8.0)) {
            return;
        }
        action.accept(pos.get());
    }

    private static void push(ServerPlayer p, JsonObject state) {
        WebNet.push(p, SCREEN, state);
    }

    public static String locale(ServerPlayer p) {
        return p.getLanguage().toLowerCase(Locale.ROOT);
    }

    public static long now(ServerPlayer p) {
        return p.server.overworld().getGameTime();
    }

    // --- en-tête commun et vues ---

    public static JsonObject base(ServerPlayer p, String view) {
        ShopService s = ShopService.get(p.server);
        JsonObject o = new JsonObject();
        o.addProperty("view", view);
        o.addProperty("balance", EconomyService.get(p.server).balance(p.getUUID()));
        o.addProperty("cartCount", ShopCarts.get(p.getUUID()).size());
        JsonArray cats = new JsonArray();
        for (Category c : s.catalog().categories()) {
            JsonObject co = new JsonObject();
            co.addProperty("id", c.id());
            String n = c.name().resolve(locale(p));
            co.addProperty("name", n.isEmpty() ? c.id() : n);
            net.minecraft.resources.ResourceLocation rl = net.minecraft.resources.ResourceLocation.tryParse(c.icon());
            co.add("icon", WebJson.item(CatalogJson.stack(rl == null ? new net.minecraft.resources.ResourceLocation("minecraft", "chest") : rl)));
            cats.add(co);
        }
        o.add("categories", cats);
        return o;
    }

    public static JsonObject listState(ServerPlayer p, JsonObject in) {
        ShopService s = ShopService.get(p.server);
        boolean sellTab = "sell".equals(str(in, "tab", 8));
        ShopSort sort = switch (str(in, "sort", 16)) {
            case "price_asc" -> ShopSort.PRICE_ASC;
            case "price_desc" -> ShopSort.PRICE_DESC;
            case "trend" -> ShopSort.TREND;
            default -> ShopSort.NAME;
        };
        String category = str(in, "category", 64);
        ShopQuery q = new ShopQuery(text(in, "text", 64), category, sort, intIn(in, "page", 0, 999, 0), sellTab);
        JsonObject o = base(p, "list");
        o.add("list", CatalogJson.page(s.query(p.getUUID(), q, locale(p)), s, p.getUUID(), locale(p), now(p), OptionalLong.empty()));
        JsonObject qo = new JsonObject();
        qo.addProperty("text", q.text());
        qo.addProperty("category", q.category());
        qo.addProperty("sort", sort.name().toLowerCase(Locale.ROOT));
        qo.addProperty("tab", sellTab ? "sell" : "buy");
        o.add("query", qo);
        return o;
    }

    static JsonObject productState(ServerPlayer p, JsonObject in) {
        ShopService s = ShopService.get(p.server);
        JsonObject o = base(p, "product");
        Optional<Article> a = s.catalog().article(str(in, "id", 64)).filter(x -> s.visibleTo(p.getUUID(), x));
        if (a.isEmpty()) {
            return listState(p, new JsonObject());
        }
        o.add("product", CatalogJson.product(a.get(), s, p.getUUID(), locale(p), now(p), OptionalLong.empty()));
        return o;
    }

    /** Un article entre au panier seulement s'il existe, s'achète et est visible : le reste est de toute façon refusé à l'achat. */
    private static boolean cartAccepts(ServerPlayer p, String id) {
        ShopService s = ShopService.get(p.server);
        return s.catalog().article(id).filter(Article::buyable).filter(x -> s.visibleTo(p.getUUID(), x)).isPresent()
                && (ShopCarts.get(p.getUUID()).size() < fr.eriniumgroup.skyzer.shop.ShopConfig.maxCartLines()
                || ShopCarts.get(p.getUUID()).stream().anyMatch(l -> l.articleId().equals(id)));
    }

    /** Le panier avec son devis ; {@code message} = résultat du dernier paiement ou de la dernière vente. */
    static JsonObject cartState(ServerPlayer p, Component message, boolean messageOk) {
        ShopService s = ShopService.get(p.server);
        List<CartLine> cart = ShopCarts.get(p.getUUID());
        JsonObject o = base(p, "cart");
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
        JsonObject c = new JsonObject();
        c.add("lines", lines);
        c.addProperty("itemsCents", items);
        c.addProperty("totalCents", items);
        if (!cart.isEmpty()) {
            Quote q = s.quote(p.getUUID(), cart, 0);
            q.error().ifPresent(e -> c.add("error", WebJson.text(e)));
        }
        o.add("cart", c);
        if (message != null) {
            JsonObject m = new JsonObject();
            m.addProperty("ok", messageOk);
            m.add("text", WebJson.text(message));
            o.add("message", m);
        }
        return o;
    }

    /** {@code {buyQuote: {id, count, cents}}} : le prix de cette quantité, hausse comprise ; vide si l'article ne s'achète pas. */
    public static JsonObject buyQuote(ServerPlayer p, JsonObject in) {
        ShopService s = ShopService.get(p.server);
        String id = str(in, "id", 64);
        int count = intIn(in, "count", 1, MAX_QUANTITY, 1);
        JsonObject o = new JsonObject();
        s.catalog().article(id).filter(Article::buyable).filter(a -> s.visibleTo(p.getUUID(), a)).ifPresent(a -> {
            JsonObject q = new JsonObject();
            q.addProperty("id", id);
            q.addProperty("count", count);
            q.addProperty("cents", s.buyQuote(a, count, now(p)));
            o.add("buyQuote", q);
        });
        return o;
    }

    /** Le panier coûte-t-il plus que le total affiché quand le joueur a payé ({@code accepted}) ? D'autres achètent aussi. */
    public static boolean pricier(ServerPlayer p, JsonObject in, long fee) {
        if (!in.has("accepted") || !in.get("accepted").isJsonPrimitive() || !in.get("accepted").getAsJsonPrimitive().isNumber()) {
            return false;
        }
        Quote q = ShopService.get(p.server).quote(p.getUUID(), ShopCarts.get(p.getUUID()), fee);
        return q.error().isEmpty() && q.totalCents() > in.get("accepted").getAsDouble();
    }

    static JsonObject checkout(ServerPlayer p, JsonObject in) {
        ShopService s = ShopService.get(p.server);
        if (pricier(p, in, 0)) {
            return cartState(p, fr.eriniumgroup.skyzer.core.text.Texts.tr("shop.error.price_up"), false);
        }
        PurchaseResult r = s.purchase(p.getUUID(), ShopCarts.get(p.getUUID()), new PlayerInventorySink(p), OrderChannel.COMPTOIR);
        if (r.ok()) {
            EconomyService.get(p.server).handled(p, -r.totalCents());
            ShopCarts.clear(p.getUUID());
            QuestEvents.fire(p, QuestEvent.SHOP_BOUGHT);
        }
        return cartState(p, r.message(), r.ok());
    }

    // --- vente ---

    /** Objets vendables de l'inventaire, regroupés par article rachetant (le même choix que celui de {@code ShopService.sell}). */
    static JsonObject sellState(ServerPlayer p, Component message, boolean messageOk) {
        ShopService s = ShopService.get(p.server);
        Map<String, Integer> counts = new LinkedHashMap<>();
        Map<String, Article> articles = new LinkedHashMap<>();
        for (ItemStack st : p.getInventory().items) {
            if (st.isEmpty()) {
                continue;
            }
            Optional<Article> a = s.buybackArticle(st).filter(x -> s.visibleTo(p.getUUID(), x));
            if (a.isPresent()) {
                articles.put(a.get().id(), a.get());
                counts.merge(a.get().id(), st.getCount(), Integer::sum);
            }
        }
        JsonObject o = base(p, "sell");
        JsonArray lines = new JsonArray();
        for (Map.Entry<String, Integer> e : counts.entrySet()) {
            Article a = articles.get(e.getKey());
            JsonObject lo = new JsonObject();
            lo.addProperty("id", a.id());
            lo.addProperty("name", a.name().resolve(locale(p)));
            lo.add("item", WebJson.item(CatalogJson.stack(a)));
            lo.addProperty("count", e.getValue());
            lo.addProperty("unit", s.buybackUnitPrice(a, now(p)));
            OptionalInt left = s.sellLeft(p.getUUID(), a);
            int max = Math.min(e.getValue(), Math.min(MAX_QUANTITY, left.orElse(MAX_QUANTITY)));
            left.ifPresent(n -> lo.addProperty("left", n));
            lo.addProperty("max", max);
            lo.addProperty("total", s.buybackQuote(a, max, now(p)));
            lo.addProperty("trend", CatalogJson.trendName(s.trend(a, now(p))));
            lines.add(lo);
        }
        o.add("sell", lines);
        if (message != null) {
            JsonObject m = new JsonObject();
            m.addProperty("ok", messageOk);
            m.add("text", WebJson.text(message));
            o.add("message", m);
        }
        return o;
    }

    /**
     * Vente : retire de l'inventaire, jusqu'à {@code count} par article, les piles que cet article rachète, puis crédite par
     * {@link ShopService#sell} ; ce que le service refuse est rendu au joueur.
     */
    static JsonObject sell(ServerPlayer p, JsonObject in) {
        ShopService s = ShopService.get(p.server);
        Map<String, Integer> wanted = new LinkedHashMap<>();
        if (in.has("lines") && in.get("lines").isJsonArray()) {
            JsonArray arr = in.getAsJsonArray("lines");
            if (arr.size() > MAX_SELL_LINES) {
                return sellState(p, fr.eriniumgroup.skyzer.core.text.Texts.tr("shop.error.bad_quantity"), false);
            }
            for (JsonElement e : arr) {
                if (!e.isJsonObject()) {
                    continue;
                }
                String id = str(e.getAsJsonObject(), "id", 64);
                int n = intIn(e.getAsJsonObject(), "count", 0, MAX_QUANTITY, 0);
                if (!id.isEmpty() && n > 0) {
                    wanted.merge(id, n, Integer::sum);
                }
            }
        }
        if (wanted.isEmpty()) {
            return sellState(p, fr.eriniumgroup.skyzer.core.text.Texts.tr("shop.error.empty"), false);
        }
        List<ItemStack> taken = new ArrayList<>();
        var inv = p.getInventory();
        for (int i = 0; i < inv.items.size(); i++) {
            ItemStack st = inv.items.get(i);
            if (st.isEmpty()) {
                continue;
            }
            Optional<Article> a = s.buybackArticle(st).filter(x -> s.visibleTo(p.getUUID(), x));
            if (a.isEmpty() || !wanted.containsKey(a.get().id())) {
                continue;
            }
            int left = wanted.get(a.get().id());
            int n = Math.min(left, st.getCount());
            taken.add(st.split(n));
            wanted.put(a.get().id(), left - n);
            if (st.isEmpty()) {
                inv.items.set(i, ItemStack.EMPTY);
            }
        }
        if (taken.isEmpty()) {
            return sellState(p, fr.eriniumgroup.skyzer.core.text.Texts.tr("shop.error.nothing_to_sell"), false);
        }
        SaleResult r = s.sell(p.getUUID(), taken, now(p), OrderChannel.COMPTOIR);
        if (!r.rejected().isEmpty()) {
            new PlayerInventorySink(p).accept(r.rejected());
        }
        inv.setChanged();
        EconomyService.get(p.server).handled(p, r.creditedCents());
        if (r.sold().isEmpty()) {
            return sellState(p, fr.eriniumgroup.skyzer.core.text.Texts.tr(r.limited() ? "shop.error.sell_limit" : "shop.error.nothing_to_sell"), false);
        }
        QuestEvents.fire(p, QuestEvent.SHOP_SOLD);
        int count = r.sold().stream().mapToInt(l -> l.count()).sum();
        return sellState(p, fr.eriniumgroup.skyzer.core.text.Texts.tr("shop.sell.ok", count,
                fr.eriniumgroup.skyzer.economy.Money.format(r.creditedCents(), fr.eriniumgroup.skyzer.economy.Money.locale(p))), true);
    }

    // --- commandes ---

    static JsonObject ordersState(ServerPlayer p, int page) {
        ShopService s = ShopService.get(p.server);
        JsonObject o = base(p, "orders");
        JsonArray items = new JsonArray();
        for (OrderRecord r : s.orders(p.getUUID(), page)) {
            items.add(CatalogJson.order(r, s, locale(p)));
        }
        JsonObject oo = new JsonObject();
        oo.add("items", items);
        oo.addProperty("page", page);
        oo.addProperty("hasMore", !s.orders(p.getUUID(), page + 1).isEmpty());
        o.add("orders", oo);
        return o;
    }

    // --- lecture tolérante des payloads ---

    public static String str(JsonObject o, String k, int max) {
        if (!o.has(k) || !o.get(k).isJsonPrimitive()) {
            return "";
        }
        String s = o.get(k).getAsString();
        return s.length() > max || !Guard.shortString(s, max) ? "" : s;
    }

    /** Texte libre optionnel : vide accepté, caractères de contrôle ou excès de longueur refusés (vide). */
    public static String text(JsonObject o, String k, int max) {
        if (!o.has(k) || !o.get(k).isJsonPrimitive()) {
            return "";
        }
        String s = o.get(k).getAsString();
        return s.isEmpty() || !Guard.shortString(s, max) ? "" : s;
    }

    public static int intIn(JsonObject o, String k, int min, int max, int def) {
        if (!o.has(k) || !o.get(k).isJsonPrimitive() || !o.get(k).getAsJsonPrimitive().isNumber()) {
            return def;
        }
        double d = o.get(k).getAsDouble();
        if (Double.isNaN(d)) {
            return def;
        }
        return (int) Math.max(min, Math.min(max, d));
    }
}
