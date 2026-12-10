package fr.eriniumgroup.skyzer.shop.catalog;

import fr.eriniumgroup.skyzer.shop.Buyback;
import fr.eriniumgroup.skyzer.shop.Trend;
import net.minecraft.resources.ResourceLocation;

import java.text.Collator;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/** Catalogue immuable : catégories et articles lus des JSON (§7.2). */
public final class ShopCatalog {

    public static final int DEFAULT_PAGE_SIZE = 12;
    private static final java.util.regex.Pattern DIACRITICS = java.util.regex.Pattern.compile("\\p{M}+");

    private final List<Category> categories;
    private final Map<String, Article> byId;
    private final List<Article> articles;
    private final Map<ResourceLocation, List<Article>> sellableByItem;
    private final Map<ResourceLocation, List<Article>> buyableByItem;
    private final int pageSize;

    public ShopCatalog(List<Category> categories, List<Article> articles) {
        this(categories, articles, DEFAULT_PAGE_SIZE);
    }

    public ShopCatalog(List<Category> categories, List<Article> articles, int pageSize) {
        List<Category> cats = new ArrayList<>(categories);
        cats.sort(Comparator.comparingInt(Category::order).thenComparing(Category::id));
        this.categories = List.copyOf(cats);
        Map<String, Article> map = new LinkedHashMap<>();
        for (Article a : articles) {
            map.putIfAbsent(a.id(), a);
        }
        this.byId = Map.copyOf(map);
        this.articles = List.copyOf(map.values());
        this.sellableByItem = this.articles.stream().filter(Article::sellable)
                .collect(Collectors.groupingBy(Article::item));
        this.buyableByItem = this.articles.stream().filter(Article::buyable)
                .collect(Collectors.groupingBy(Article::item));
        this.pageSize = Math.max(1, pageSize);
    }

    public ShopCatalog withPageSize(int size) {
        return new ShopCatalog(categories, articles, size);
    }

    public List<Category> categories() {
        return categories;
    }

    public List<Article> articles() {
        return articles;
    }

    /** Articles rachetables de cet objet, dans l'ordre du catalogue (index construit au chargement). */
    public List<Article> sellable(ResourceLocation item) {
        return sellableByItem.getOrDefault(item, List.of());
    }

    /**
     * L'article tel que le Comptoir le rachète : son prix de rachat est plafonné au plus bas prix d'achat de tout article
     * (lui compris) dont il reprendrait la marchandise. Un catalogue incohérent ne permet donc pas d'acheter puis revendre
     * à profit. Rend {@code a} lui-même quand rien n'est à plafonner.
     */
    public Article buyback(Article a) {
        if (!a.sellable()) {
            return a;
        }
        long cap = a.buyPrice().orElse(Long.MAX_VALUE);
        for (Article sold : buyableByItem.getOrDefault(a.item(), List.of())) {
            if (!sold.id().equals(a.id()) && Buyback.takesGoodsOf(a, sold)) {
                cap = Math.min(cap, sold.buyPrice().getAsLong());
            }
        }
        return a.sellPrice().getAsLong() > cap ? a.withSellPrice(cap) : a;
    }

    /**
     * Enregistrer {@code candidate} (à la place de l'article de même id) créerait-il un achat puis revente à profit,
     * avec lui-même ou avec un autre article du même objet ?
     */
    public boolean wouldProfit(Article candidate) {
        if (candidate.sellsAboveBuy()) {
            return true;
        }
        return articles.stream().filter(o -> !o.id().equals(candidate.id()))
                .anyMatch(o -> profits(o, candidate) || profits(candidate, o));
    }

    private static boolean profits(Article bought, Article sold) {
        return bought.buyable() && sold.sellable() && sold.sellPrice().getAsLong() > bought.buyPrice().getAsLong()
                && Buyback.takesGoodsOf(sold, bought);
    }

    public Optional<Article> article(String id) {
        return Optional.ofNullable(byId.get(id));
    }

    public int pageSize() {
        return pageSize;
    }

    /**
     * Liste filtrée, triée et paginée. {@code visible} masque (réputation, objet inconnu) ; {@code sortPrice} donne le prix
     * trié (achat dans l'onglet Acheter, rachat courant dans l'onglet Vendre) ; {@code trend} sert au tri par tendance.
     */
    public CatalogPage query(ShopQuery q, Predicate<Article> visible, Function<Article, Long> sortPrice,
                             Function<Article, Trend> trend, String locale) {
        String needle = normalize(q.text());
        List<Article> hits = new ArrayList<>();
        for (Article a : articles) {
            if (!(q.sellTab() ? a.sellable() : a.buyable()) || !visible.test(a)) {
                continue;
            }
            if (!q.category().isEmpty() && !q.category().equals(a.category())) {
                continue;
            }
            if (!needle.isEmpty() && !matches(a, needle, locale)) {
                continue;
            }
            hits.add(a);
        }
        Collator collator = Collator.getInstance(Locale.forLanguageTag(locale == null ? "en-US" : locale.replace('_', '-')));
        Comparator<Article> byName = (x, y) -> collator.compare(x.name().resolve(locale), y.name().resolve(locale));
        Comparator<Article> tie = Comparator.comparingInt(Article::order).thenComparing(Article::id);
        Comparator<Article> cmp = switch (q.sort()) {
            case PRICE_ASC -> Comparator.comparing((Article a) -> price(sortPrice, a)).thenComparing(tie);
            case PRICE_DESC -> Comparator.comparing((Article a) -> price(sortPrice, a)).reversed().thenComparing(tie);
            case NAME -> byName.thenComparing(tie);
            case TREND -> Comparator.comparingInt((Article a) -> trendRank(trend.apply(a))).thenComparing(byName).thenComparing(tie);
        };
        hits.sort(cmp);
        int total = hits.size();
        int pages = Math.max(1, (total + pageSize - 1) / pageSize);
        int page = Math.min(q.page(), pages - 1);
        int from = page * pageSize;
        return new CatalogPage(List.copyOf(hits.subList(from, Math.min(total, from + pageSize))), page, pages, total);
    }

    private static long price(Function<Article, Long> f, Article a) {
        Long p = f.apply(a);
        return p == null ? Long.MAX_VALUE : p;
    }

    private static int trendRank(Trend t) {
        return t == Trend.UP ? 0 : t == Trend.FLAT ? 1 : 2;
    }

    private static boolean matches(Article a, String needle, String locale) {
        if (normalize(a.name().resolve(locale)).contains(needle) || normalize(a.item().toString()).contains(needle)) {
            return true;
        }
        for (String n : a.name().byLocale().values()) {
            if (normalize(n).contains(needle)) {
                return true;
            }
        }
        return false;
    }

    /** Minuscules sans accents. */
    public static String normalize(String s) {
        String d = Normalizer.normalize(s, Normalizer.Form.NFD);
        return DIACRITICS.matcher(d).replaceAll("").toLowerCase(Locale.ROOT).strip();
    }
}
