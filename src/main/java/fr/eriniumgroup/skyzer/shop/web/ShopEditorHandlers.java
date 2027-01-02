package fr.eriniumgroup.skyzer.shop.web;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.core.config.DataDir;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.economy.Money;
import fr.eriniumgroup.skyzer.core.progress.SkyzerOrder;
import fr.eriniumgroup.skyzer.shop.ShopPermissions;
import fr.eriniumgroup.skyzer.shop.ShopService;
import fr.eriniumgroup.skyzer.shop.catalog.Article;
import fr.eriniumgroup.skyzer.shop.catalog.ArticleMarket;
import fr.eriniumgroup.skyzer.shop.catalog.CatalogText;
import fr.eriniumgroup.skyzer.shop.catalog.CatalogWriter;
import fr.eriniumgroup.skyzer.shop.catalog.Category;
import fr.eriniumgroup.skyzer.shop.catalog.ItemMatch;
import fr.eriniumgroup.skyzer.shop.catalog.RepRequirement;
import fr.eriniumgroup.skyzer.shop.catalog.ShopCatalog;
import fr.eriniumgroup.skyzer.web.WebActionRouter;
import fr.eriniumgroup.skyzer.web.WebJson;
import fr.eriniumgroup.skyzer.web.WebNet;
import fr.eriniumgroup.skyzer.web.WebSessions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Éditeur du catalogue (staff). Chaque action revalide : joueur réel, menu d'éditeur ouvert par CE joueur et encore
 * valide, droit d'édition. Le client n'envoie que des textes de champs ; l'objet vient de la case « modèle » du menu.
 * Les méthodes {@code save}, {@code delete} et {@code saveCategories} sont publiques et sans joueur réseau pour les tests.
 */
public final class ShopEditorHandlers {

    public static final String SCREEN = ShopEditorMenu.SCREEN;
    public static final int LIST_PAGE = 12;
    private static final Pattern ARTICLE_ID = Pattern.compile("[a-z0-9_]{1,48}");
    private static final int MAX_CATEGORIES = 24;
    private static final long MAX_STOCK = 1_000_000_000L;
    private static final int MAX_ORDER = 100_000;

    private static int catalogVersion;

    /** Résultat d'une opération : {@code code} est un de {@link EditorMessages#CODES}. */
    public record Result(boolean ok, String code) {
        static Result ok(String code) {
            return new Result(true, code);
        }

        static Result no(String code) {
            return new Result(false, code);
        }
    }

    private ShopEditorHandlers() {}

    // --- enregistrement et ouverture ---

    public static void register() {
        WebActionRouter.register(SCREEN, "list", (p, in) -> withMenu(p, () -> push(p, in, null, null)));
        WebActionRouter.register(SCREEN, "load", (p, in) -> withMenu(p, () -> {
            String id = str(in, "id", 64);
            push(p, in, ShopService.get(p.server).catalog().article(id).orElse(null), null);
        }));
        WebActionRouter.register(SCREEN, "save", (p, in) -> withMenu(p, () -> {
            ShopEditorMenu m = (ShopEditorMenu) p.containerMenu;
            JsonObject a = in.has("article") && in.get("article").isJsonObject() ? in.getAsJsonObject("article") : new JsonObject();
            Result r = save(p.getUUID(), ShopPermissions.canEdit(p), a, m.template(), ShopService.get(p.server));
            if (r.ok()) {
                notifyCatalogChanged(p.server);
            }
            String id = str(a, "id", 64);
            push(p, in, ShopService.get(p.server).catalog().article(id).orElse(null), r);
        }));
        WebActionRouter.register(SCREEN, "delete", (p, in) -> withMenu(p, () -> {
            Result r = delete(ShopPermissions.canEdit(p), str(in, "id", 64), ShopService.get(p.server));
            if (r.ok()) {
                notifyCatalogChanged(p.server);
            }
            push(p, in, null, r);
        }));
        WebActionRouter.register(SCREEN, "save_categories", (p, in) -> withMenu(p, () -> {
            JsonArray cats = in.has("categories") && in.get("categories").isJsonArray() ? in.getAsJsonArray("categories") : new JsonArray();
            Result r = saveCategories(ShopPermissions.canEdit(p), cats, ShopService.get(p.server));
            if (r.ok()) {
                notifyCatalogChanged(p.server);
            }
            push(p, in, null, r);
        }));
    }

    /** Ouvre l'éditeur ; {@code pos} = Comptoir d'où l'on vient, ou {@code null} (commande). */
    public static boolean open(ServerPlayer p, @Nullable BlockPos pos) {
        if (!Guard.realPlayer(p) || !ShopPermissions.canEdit(p)) {
            return false;
        }
        JsonObject init = state(p, new JsonObject(), null, null, null);
        WebNet.openMenu(p, new SimpleMenuProvider((id, inv, pl) -> new ShopEditorMenu(id, inv, pos),
                Component.translatable("skyzer_beyond.shop.editor.title")), buf -> { }, SCREEN, init, pos);
        return true;
    }

    private static void withMenu(ServerPlayer p, Runnable r) {
        if (!Guard.realPlayer(p) || !(p.containerMenu instanceof ShopEditorMenu m) || !m.stillValid(p)) {
            return;
        }
        if (WebSessions.current(p).filter(SCREEN::equals).isEmpty()) {
            return;
        }
        r.run();
    }

    /** Prévient les écrans ouverts qui lisent le catalogue : ils redemandent leur page. */
    public static void notifyCatalogChanged(MinecraftServer server) {
        catalogVersion++;
        JsonObject patch = new JsonObject();
        patch.addProperty("catalogVersion", catalogVersion);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            Optional<String> cur = WebSessions.current(p);
            if (cur.isPresent() && (cur.get().equals("comptoir") || cur.get().equals("terminal_commande") || cur.get().equals(SCREEN))) {
                WebNet.patch(p, cur.get(), patch);
            }
        }
    }

    // --- état envoyé à la page ---

    private static void push(ServerPlayer p, JsonObject in, @Nullable Article loaded, @Nullable Result r) {
        WebNet.push(p, SCREEN, state(p, in, loaded, r, p.containerMenu instanceof ShopEditorMenu m ? m.template() : null));
    }

    private static JsonObject state(ServerPlayer p, JsonObject in, @Nullable Article loaded, @Nullable Result r, @Nullable ItemStack template) {
        ShopService s = ShopService.get(p.server);
        ShopCatalog cat = s.catalog();
        String locale = p.getLanguage().toLowerCase(Locale.ROOT);
        JsonObject out = new JsonObject();
        JsonArray cats = new JsonArray();
        for (Category c : cat.categories()) {
            JsonObject o = new JsonObject();
            o.addProperty("id", c.id());
            o.addProperty("name", c.name().resolve(locale).isEmpty() ? c.id() : c.name().resolve(locale));
            o.addProperty("nameFr", c.name().byLocale().getOrDefault("fr_fr", ""));
            o.addProperty("nameEn", c.name().byLocale().getOrDefault("en_us", ""));
            o.addProperty("order", c.order());
            o.addProperty("icon", c.icon());
            cats.add(o);
        }
        out.add("categories", cats);
        out.add("list", list(cat, locale, str(in, "text", 64), str(in, "category", 64), intIn(in, "page", 0, 999, 0)));
        if (loaded != null) {
            out.add("article", articleJson(s, loaded));
        }
        if (template != null && !template.isEmpty()) {
            out.add("template", WebJson.item(template));
        }
        if (r != null) {
            out.addProperty("msg", r.code());
            out.addProperty("msgOk", r.ok());
        }
        out.addProperty("catalogVersion", catalogVersion);
        return out;
    }

    /** Liste de TOUS les articles (même désactivés à l'achat et au rachat), filtrée par texte et catégorie, paginée. */
    static JsonObject list(ShopCatalog cat, String locale, String text, String category, int page) {
        String needle = ShopCatalog.normalize(text);
        List<Article> hits = new ArrayList<>();
        for (Article a : cat.articles()) {
            if (!category.isEmpty() && !category.equals(a.category())) {
                continue;
            }
            if (!needle.isEmpty() && !ShopCatalog.normalize(a.name().resolve(locale)).contains(needle)
                    && !ShopCatalog.normalize(a.id()).contains(needle) && !ShopCatalog.normalize(a.item().toString()).contains(needle)) {
                continue;
            }
            hits.add(a);
        }
        hits.sort(java.util.Comparator.comparing(Article::category).thenComparingInt(Article::order).thenComparing(Article::id));
        int pages = Math.max(1, (hits.size() + LIST_PAGE - 1) / LIST_PAGE);
        int pg = Math.min(Math.max(0, page), pages - 1);
        JsonArray items = new JsonArray();
        for (Article a : hits.subList(pg * LIST_PAGE, Math.min(hits.size(), pg * LIST_PAGE + LIST_PAGE))) {
            JsonObject o = new JsonObject();
            o.addProperty("id", a.id());
            o.addProperty("name", a.name().resolve(locale).isEmpty() ? a.id() : a.name().resolve(locale));
            o.addProperty("category", a.category());
            o.add("item", WebJson.item(stackOf(a)));
            if (a.buyPrice().isPresent()) {
                o.addProperty("buy", a.buyPrice().getAsLong());
            }
            if (a.sellPrice().isPresent()) {
                o.addProperty("sell", a.sellPrice().getAsLong());
            }
            items.add(o);
        }
        JsonObject l = new JsonObject();
        l.add("items", items);
        l.addProperty("page", pg);
        l.addProperty("pages", pages);
        l.addProperty("total", hits.size());
        return l;
    }

    private static ItemStack stackOf(Article a) {
        return CatalogJson.stack(a);
    }

    static JsonObject articleJson(ShopService s, Article a) {
        JsonObject o = new JsonObject();
        o.addProperty("id", a.id());
        o.add("item", WebJson.item(stackOf(a)));
        o.addProperty("match", a.match() == ItemMatch.ID ? "id" : "strict");
        if (a.buyPrice().isPresent()) {
            o.addProperty("buy", a.buyPrice().getAsLong());
        }
        if (a.sellPrice().isPresent()) {
            o.addProperty("sell", a.sellPrice().getAsLong());
        }
        a.stock().ifPresent(n -> o.addProperty("stock", n));
        s.remainingStock(a).ifPresent(n -> o.addProperty("left", n));
        if (a.dailyLimit().isPresent()) {
            o.addProperty("limit", a.dailyLimit().getAsInt());
        }
        a.reputation().ifPresent(r -> {
            o.addProperty("repOrder", r.order().id());
            o.addProperty("repTier", r.tier());
        });
        o.addProperty("category", a.category());
        o.addProperty("order", a.order());
        o.addProperty("nameFr", a.name().byLocale().getOrDefault("fr_fr", ""));
        o.addProperty("nameEn", a.name().byLocale().getOrDefault("en_us", ""));
        o.addProperty("descFr", a.description().byLocale().getOrDefault("fr_fr", ""));
        o.addProperty("descEn", a.description().byLocale().getOrDefault("en_us", ""));
        o.addProperty("acceptDamaged", a.acceptDamaged());
        o.addProperty("acceptEnchanted", a.acceptEnchanted());
        a.market().ifPresent(m -> {
            m.referenceVolume().ifPresent(v -> o.addProperty("marketRef", v));
            m.recoveryPercentPerHour().ifPresent(v -> o.addProperty("marketRecovery", v));
            m.floorPercent().ifPresent(v -> o.addProperty("marketFloor", v));
            m.buyReferenceVolume().ifPresent(v -> o.addProperty("marketBuyRef", v));
            m.buyCapPercent().ifPresent(v -> o.addProperty("marketCap", v));
            o.addProperty("marketDisabled", m.disabled());
            m.restockPerDay().ifPresent(v -> o.addProperty("restock", v));
            m.dailySellLimit().ifPresent(v -> o.addProperty("sellLimit", v));
        });
        return o;
    }

    // --- opérations (testables sans joueur réseau) ---

    /** Valide, écrit le fichier de la catégorie, recharge le catalogue. Rien n'est écrit au moindre champ invalide. */
    public static Result save(UUID actor, boolean staff, JsonObject payload, ItemStack template, ShopService s) {
        if (!staff) {
            return Result.no("not_staff");
        }
        String id = str(payload, "id", 64);
        if (!ARTICLE_ID.matcher(id).matches()) {
            return Result.no("invalid_id");
        }
        String category = str(payload, "category", 64);
        if (s.catalog().categories().stream().noneMatch(c -> c.id().equals(category))) {
            return Result.no("invalid_category");
        }
        ItemMatch match = "id".equals(str(payload, "match", 8)) ? ItemMatch.ID : ItemMatch.STRICT;

        ResourceLocation item;
        Optional<CompoundTag> nbt = Optional.empty();
        if (template != null && !template.isEmpty() && template.getItem() != Items.AIR) {
            item = BuiltInRegistries.ITEM.getKey(template.getItem());
            if (match == ItemMatch.STRICT && template.hasTag() && !template.getTag().isEmpty()) {
                nbt = Optional.of(template.getTag().copy());
            }
        } else {
            Optional<Article> existing = s.catalog().article(id);
            if (existing.isEmpty()) {
                return Result.no("no_template");
            }
            item = existing.get().item();
            nbt = match == ItemMatch.STRICT ? existing.get().nbt() : Optional.empty();
        }

        OptionalLong buy, sell, stock;
        OptionalInt limit;
        int order;
        int tier = 0;
        Optional<RepRequirement> rep = Optional.empty();
        ArticleMarket market;
        try {
            buy = price(payload, "buy");
            sell = price(payload, "sell");
            stock = optLong(payload, "stock", 0, MAX_STOCK);
            OptionalLong lim = optLong(payload, "limit", 1, 1_000_000);
            limit = lim.isPresent() ? OptionalInt.of((int) lim.getAsLong()) : OptionalInt.empty();
            OptionalLong ord = optLong(payload, "order", -MAX_ORDER, MAX_ORDER);
            order = ord.isPresent() ? (int) ord.getAsLong() : 0;
            String repOrder = str(payload, "repOrder", 16);
            if (!repOrder.isEmpty()) {
                Optional<SkyzerOrder> so = SkyzerOrder.byId(repOrder);
                OptionalLong t = optLong(payload, "repTier", 0, 10);
                if (so.isEmpty() || t.isEmpty()) {
                    return Result.no("invalid_number");
                }
                tier = (int) t.getAsLong();
                rep = Optional.of(new RepRequirement(so.get(), tier));
            }
            OptionalLong ref = optLong(payload, "marketRef", 1, ArticleMarket.MAX_REFERENCE);
            OptionalLong recovery = optLong(payload, "marketRecovery", 1, 100);
            OptionalLong floor = optLong(payload, "marketFloor", 0, 100);
            OptionalLong restock = optLong(payload, "restock", 0, ArticleMarket.MAX_PER_DAY);
            OptionalLong sellLimit = optLong(payload, "sellLimit", 0, ArticleMarket.MAX_PER_DAY);
            OptionalLong buyRef = optLong(payload, "marketBuyRef", 1, ArticleMarket.MAX_REFERENCE);
            OptionalLong cap = optLong(payload, "marketCap", 100, ArticleMarket.MAX_CAP);
            market = new ArticleMarket(ref,
                    recovery.isPresent() ? OptionalInt.of((int) recovery.getAsLong()) : OptionalInt.empty(),
                    floor.isPresent() ? OptionalInt.of((int) floor.getAsLong()) : OptionalInt.empty(),
                    bool(payload, "marketDisabled"),
                    restock.isPresent() ? OptionalInt.of((int) restock.getAsLong()) : OptionalInt.empty(),
                    sellLimit.isPresent() ? OptionalInt.of((int) sellLimit.getAsLong()) : OptionalInt.empty(), buyRef,
                    cap.isPresent() ? OptionalInt.of((int) cap.getAsLong()) : OptionalInt.empty());
        } catch (NumberFormatException e) {
            return Result.no(e.getMessage() != null && e.getMessage().equals("price") ? "invalid_price" : "invalid_number");
        }

        String nameFr = text(payload, "nameFr", 64), nameEn = text(payload, "nameEn", 64);
        String descFr = text(payload, "descFr", 256), descEn = text(payload, "descEn", 256);
        if (nameFr == null || nameEn == null || descFr == null || descEn == null) {
            return Result.no("invalid_text");
        }
        Article a = new Article(id, item, nbt, match, buy, sell, stock, limit, rep, category, order,
                localized(nameFr, nameEn), localized(descFr, descEn), bool(payload, "acceptDamaged"), bool(payload, "acceptEnchanted"),
                market.isDefault() ? Optional.empty() : Optional.of(market));
        if (s.catalog().wouldProfit(a)) {
            return Result.no("sell_above_buy");
        }
        // un autre champ modifié ne remplit pas un stock entamé
        boolean newStock = s.catalog().article(id).map(old -> !old.stock().equals(stock)).orElse(true);
        try {
            CatalogWriter.saveArticle(DataDir.of("shop"), a);
        } catch (IOException e) {
            SkyzerBeyond.LOGGER.error("[skyzer_beyond] Counter: could not write article '{}'", id, e);
            return Result.no("io_error");
        }
        s.reload();
        if (newStock) {
            s.setStock(id, stock);
        }
        SkyzerBeyond.LOGGER.info("[skyzer_beyond] Counter: article '{}' saved by {}", id, actor);
        return Result.ok("saved");
    }

    public static Result delete(boolean staff, String id, ShopService s) {
        if (!staff) {
            return Result.no("not_staff");
        }
        if (s.catalog().article(id).isEmpty()) {
            return Result.no("unknown_article");
        }
        try {
            CatalogWriter.deleteArticle(DataDir.of("shop"), id);
        } catch (IOException e) {
            SkyzerBeyond.LOGGER.error("[skyzer_beyond] Counter: could not delete article '{}'", id, e);
            return Result.no("io_error");
        }
        s.reload();
        return Result.ok("deleted");
    }

    /** Remplace la liste des catégories ; refuse d'en retirer une qui sert encore à un article. */
    public static Result saveCategories(boolean staff, JsonArray cats, ShopService s) {
        if (!staff) {
            return Result.no("not_staff");
        }
        if (cats.size() > MAX_CATEGORIES) {
            return Result.no("invalid_category");
        }
        List<Category> out = new ArrayList<>();
        Set<String> ids = new HashSet<>();
        for (JsonElement e : cats) {
            if (!e.isJsonObject()) {
                return Result.no("invalid_category");
            }
            JsonObject o = e.getAsJsonObject();
            String id = str(o, "id", 64);
            if (!ARTICLE_ID.matcher(id).matches() || !ids.add(id)) {
                return Result.no("invalid_category");
            }
            String fr = text(o, "nameFr", 64), en = text(o, "nameEn", 64);
            if (fr == null || en == null) {
                return Result.no("invalid_text");
            }
            String icon = str(o, "icon", 64);
            ResourceLocation rl = ResourceLocation.tryParse(icon);
            if (rl == null || !BuiltInRegistries.ITEM.containsKey(rl)) {
                return Result.no("invalid_icon");
            }
            int order;
            try {
                OptionalLong ord = optLong(o, "order", -MAX_ORDER, MAX_ORDER);
                order = ord.isPresent() ? (int) ord.getAsLong() : 0;
            } catch (NumberFormatException ex) {
                return Result.no("invalid_number");
            }
            out.add(new Category(id, localized(fr, en), order, icon));
        }
        for (Article a : s.catalog().articles()) {
            if (!ids.contains(a.category())) {
                return Result.no("category_in_use");
            }
        }
        try {
            CatalogWriter.saveCategories(DataDir.of("shop"), out);
        } catch (IOException e) {
            SkyzerBeyond.LOGGER.error("[skyzer_beyond] Counter: could not write the categories", e);
            return Result.no("io_error");
        }
        s.reload();
        return Result.ok("categories_saved");
    }

    // --- lecture tolérante du JSON de la page ---

    private static CatalogText localized(String fr, String en) {
        java.util.Map<String, String> m = new java.util.LinkedHashMap<>();
        if (!fr.isEmpty()) {
            m.put("fr_fr", fr);
        }
        if (!en.isEmpty()) {
            m.put("en_us", en);
        }
        return new CatalogText(m);
    }

    private static String str(JsonObject o, String k, int max) {
        if (!o.has(k) || !o.get(k).isJsonPrimitive()) {
            return "";
        }
        String s = o.get(k).getAsString();
        return s.length() > max ? "" : s;
    }

    /** Texte libre sans caractère de contrôle ; {@code null} si trop long ou illisible. */
    @Nullable
    private static String text(JsonObject o, String k, int max) {
        if (!o.has(k) || o.get(k).isJsonNull()) {
            return "";
        }
        if (!o.get(k).isJsonPrimitive()) {
            return null;
        }
        String s = o.get(k).getAsString().strip();
        if (s.length() > max) {
            return null;
        }
        for (int i = 0; i < s.length(); i++) {
            if (Character.isISOControl(s.charAt(i))) {
                return null;
            }
        }
        return s;
    }

    private static boolean bool(JsonObject o, String k) {
        return o.has(k) && o.get(k).isJsonPrimitive() && o.get(k).getAsJsonPrimitive().isBoolean() && o.get(k).getAsBoolean();
    }

    private static int intIn(JsonObject o, String k, int min, int max, int def) {
        if (!o.has(k) || !o.get(k).isJsonPrimitive() || !o.get(k).getAsJsonPrimitive().isNumber()) {
            return def;
        }
        return Math.max(min, Math.min(max, o.get(k).getAsInt()));
    }

    /** Prix saisi ({@code "2,50"}) en centimes ; vide ou absent = désactivé ; illisible = {@code NumberFormatException("price")}. */
    private static OptionalLong price(JsonObject o, String k) {
        if (!o.has(k) || o.get(k).isJsonNull()) {
            return OptionalLong.empty();
        }
        if (!o.get(k).isJsonPrimitive()) {
            throw new NumberFormatException("price");
        }
        String s = o.get(k).getAsString().strip();
        if (s.isEmpty()) {
            return OptionalLong.empty();
        }
        OptionalLong cents = Money.parse(s);
        if (cents.isEmpty()) {
            throw new NumberFormatException("price");
        }
        return cents;
    }

    /** Entier optionnel borné ; vide = absent ; hors bornes ou illisible = {@code NumberFormatException}. */
    private static OptionalLong optLong(JsonObject o, String k, long min, long max) {
        if (!o.has(k) || o.get(k).isJsonNull()) {
            return OptionalLong.empty();
        }
        if (!o.get(k).isJsonPrimitive()) {
            throw new NumberFormatException("number");
        }
        String s = o.get(k).getAsString().strip();
        if (s.isEmpty()) {
            return OptionalLong.empty();
        }
        try {
            long v = Long.parseLong(s);
            if (v < min || v > max) {
                throw new NumberFormatException("number");
            }
            return OptionalLong.of(v);
        } catch (NumberFormatException e) {
            throw new NumberFormatException("number");
        }
    }

}
