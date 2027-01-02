package fr.eriniumgroup.skyzer.shop;

import com.mojang.datafixers.util.Either;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.core.config.DataDir;
import fr.eriniumgroup.skyzer.core.persistence.SkyzerData;
import fr.eriniumgroup.skyzer.core.progress.ReputationService;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.economy.EconomyService;
import fr.eriniumgroup.skyzer.economy.Money;
import fr.eriniumgroup.skyzer.economy.TxResult;
import fr.eriniumgroup.skyzer.economy.TxType;
import fr.eriniumgroup.skyzer.shop.catalog.Article;
import fr.eriniumgroup.skyzer.shop.catalog.ArticleMarket;
import fr.eriniumgroup.skyzer.shop.catalog.CatalogLoader;
import fr.eriniumgroup.skyzer.shop.catalog.CatalogPage;
import fr.eriniumgroup.skyzer.shop.catalog.LoadReport;
import fr.eriniumgroup.skyzer.shop.catalog.ShopCatalog;
import fr.eriniumgroup.skyzer.shop.catalog.ShopQuery;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Le Comptoir skyzéen : décide de tout (prix, stock, limites, réputation, solde). Les clients n'envoient que des
 * identifiants d'articles et des quantités. Fil serveur seulement ; chaque opération est atomique (contrôles complets,
 * puis effets).
 */
public final class ShopService {

    public static final int MAX_LINE_COUNT = 4096;
    public static final int ORDERS_PAGE = 10;
    private static final String RANDOM_CHARS = "0123456789abcdefghijklmnopqrstuvwxyz";

    private static ShopService instance;
    private static volatile BuybackPricer pricer = BuybackPricer.DEFAULT;
    private static volatile PurchasePricer purchases = PurchasePricer.DEFAULT;
    private static volatile TrendProvider trends = TrendProvider.DEFAULT;

    private final MinecraftServer server;
    private volatile ShopCatalog catalog = new ShopCatalog(List.of(), List.of());

    private ShopService(MinecraftServer server) {
        this.server = server;
    }

    public static synchronized ShopService get(MinecraftServer server) {
        if (instance == null || instance.server != server) {
            instance = new ShopService(server);
        }
        return instance;
    }

    public static void setBuybackPricer(BuybackPricer p) {
        pricer = p == null ? BuybackPricer.DEFAULT : p;
    }

    public static void setPurchasePricer(PurchasePricer p) {
        purchases = p == null ? PurchasePricer.DEFAULT : p;
    }

    public static void setTrendProvider(TrendProvider t) {
        trends = t == null ? TrendProvider.DEFAULT : t;
    }

    // --- catalogue ---

    public ShopCatalog catalog() {
        return catalog;
    }

    /**
     * Relit {@code config/skyzer_beyond/shop/}. Les articles dont l'objet n'existe pas au registre sont écartés avec un
     * avertissement ; si le dossier est illisible, l'ancien catalogue est gardé.
     */
    public LoadReport reload() {
        LoadReport raw;
        try {
            raw = CatalogLoader.load(DataDir.of("shop"));
        } catch (RuntimeException e) {
            SkyzerBeyond.LOGGER.error("[skyzer_beyond] unreadable Counter catalog, previous catalog kept", e);
            return new LoadReport(catalog, List.of("unreadable catalog folder: " + e.getMessage()));
        }
        List<String> warnings = new ArrayList<>(raw.warnings());
        List<Article> kept = new ArrayList<>();
        for (Article a : raw.catalog().articles()) {
            if (BuiltInRegistries.ITEM.containsKey(a.item())) {
                kept.add(a);
            } else {
                warnings.add("article '" + a.id() + "' skipped: unknown item " + a.item());
            }
        }
        ShopCatalog c = new ShopCatalog(raw.catalog().categories(), kept, ShopConfig.pageSize());
        catalog = c;
        warnings.forEach(w -> SkyzerBeyond.LOGGER.warn("[skyzer_beyond] Counter: {}", w));
        return new LoadReport(c, List.copyOf(warnings));
    }

    /** Pour les tests : installe un catalogue sans toucher aux fichiers. */
    public void reloadFrom(ShopCatalog c) {
        catalog = c;
    }

    /** Pour les GameTests : repart d'un registre vierge avant d'installer un catalogue d'essai. */
    public void resetStateForTests() {
        ledger().resetForTests();
    }

    private ShopLedger ledger() {
        ShopLedger l = SkyzerData.getDoubled(server, "shop", ShopLedger::load, ShopLedger::new, ShopLedger::new);
        if (!catalog.articles().isEmpty()) {
            restock(l, l.restockDays(today()));
        }
        return l;
    }

    /** Réassort de {@code days} jours, tout de suite. */
    public void restock(int days) {
        restock(ledger(), days);
    }

    /** Le stock limité revient peu à peu, jamais au-delà de celui du catalogue. */
    private void restock(ShopLedger l, int days) {
        for (Article a : days <= 0 ? List.<Article>of() : catalog.articles()) {
            Long left = l.stockOverride(a.id());
            if (left == null || left < 0 || a.stock().isEmpty() || left >= a.stock().getAsLong()) {
                continue;
            }
            long full = a.stock().getAsLong();
            long perDay = a.market().map(ArticleMarket::restockPerDay).orElse(OptionalInt.empty())
                    .orElse((int) Math.min(ArticleMarket.MAX_PER_DAY, (full * ShopConfig.restockPercent() + 99) / 100));
            if (perDay > 0) {
                putStock(l, a, left + perDay * days);
            }
        }
    }

    /** Stock plein : l'article suit de nouveau le catalogue. */
    private static void putStock(ShopLedger l, Article a, long n) {
        l.setStockOverride(a.id(), a.stock().isPresent() && n >= a.stock().getAsLong() ? null : (Long) n);
    }

    private EconomyService eco() {
        return EconomyService.get(server);
    }

    private long now() {
        return server.overworld().getGameTime();
    }

    private static LocalDate today() {
        return LocalDate.now(ZoneId.systemDefault());
    }

    // --- visibilité, requêtes ---

    public boolean visibleTo(UUID viewer, Article a) {
        if (a.reputation().isEmpty()) {
            return true;
        }
        var req = a.reputation().get();
        return ReputationService.get(server).tier(viewer, req.order()) >= req.tier();
    }

    public CatalogPage query(UUID viewer, ShopQuery q, String locale) {
        long now = now();
        return catalog.query(q, a -> visibleTo(viewer, a),
                a -> q.sellTab() ? buybackUnitPrice(a, now) : buyUnitPrice(a, now),
                a -> q.sellTab() ? trend(a, now) : bargain(buyTrend(a, now)), locale);
    }

    public long buybackUnitPrice(Article a, long nowTick) {
        return a.sellable() ? pricer.quote(catalog.buyback(a), 1, nowTick) : 0;
    }

    /** Ce que coûte un objet de plus, maintenant ; 0 si l'article ne s'achète pas. */
    public long buyUnitPrice(Article a, long nowTick) {
        return buyQuote(a, 1, nowTick);
    }

    /** Ce que coûteraient {@code count} objets achetés d'un coup, hausse du cours comprise : exactement ce qui sera débité. */
    public long buyQuote(Article a, int count, long nowTick) {
        return a.buyable() && count > 0 ? purchases.buyQuote(a, count, nowTick) : 0;
    }

    /** Tendance du prix d'achat : ▲ il monte, ▼ il redescend. */
    public Trend buyTrend(Article a, long nowTick) {
        Trend t = a.buyable() ? trends.buyTrend(a, nowTick) : null;
        return t == null ? Trend.FLAT : t;
    }

    /** Trier par tendance met d'abord ce qui arrange le joueur : pour un achat, ce qui baisse. */
    private static Trend bargain(Trend t) {
        return t == Trend.UP ? Trend.DOWN : t == Trend.DOWN ? Trend.UP : t;
    }

    /** Tendance du prix de rachat. */
    public Trend trend(Article a, long nowTick) {
        Trend t = trends.trend(a, nowTick);
        return t == null ? Trend.FLAT : t;
    }

    /** Stock restant : vide = illimité. */
    public OptionalLong remainingStock(Article a) {
        Long o = ledger().stockOverride(a.id());
        if (o != null) {
            return o < 0 ? OptionalLong.empty() : OptionalLong.of(o);
        }
        return a.stock();
    }

    /** Achats encore permis aujourd'hui pour ce joueur ; vide si l'article n'a pas de limite par jour. */
    public OptionalInt dailyLeft(UUID player, Article a) {
        if (a.dailyLimit().isEmpty()) {
            return OptionalInt.empty();
        }
        return OptionalInt.of(Math.max(0, a.dailyLimit().getAsInt() - ledger().boughtToday(today(), player, a.id())));
    }

    /** Objets de cet article qu'un joueur peut vendre par jour ; 0 = sans limite. */
    private int sellLimit(Article a) {
        // Les GameTests vendent par milliers : le réglage global ne vaut pas pour eux.
        return a.market().map(ArticleMarket::dailySellLimit).orElse(OptionalInt.empty())
                .orElse(server instanceof GameTestServer ? 0 : ShopConfig.dailySellLimit());
    }

    /** Ventes encore permises aujourd'hui à ce joueur ; vide si l'article n'a pas de limite. */
    public OptionalInt sellLeft(UUID seller, Article a) {
        int limit = sellLimit(a);
        return limit <= 0 || seller == null ? OptionalInt.empty()
                : OptionalInt.of(Math.max(0, limit - ledger().soldToday(today(), seller, a.id())));
    }

    /** Ce que rapporteraient {@code count} objets de cet article, baisse du cours comprise. */
    public long buybackQuote(Article a, int count, long nowTick) {
        return a.sellable() && count > 0 ? Math.max(0, pricer.quote(catalog.buyback(a), count, nowTick)) : 0;
    }

    public void setStock(String articleId, OptionalLong remaining) {
        ledger().setStockOverride(articleId, remaining.isPresent() ? Math.max(0, remaining.getAsLong()) : ShopLedger.UNLIMITED);
    }

    // --- paniers ---

    private record Entry(Article article, int count, long cents) {}

    private record Plan(List<Entry> entries, long itemsCents, Component error) {
        static Plan refused(String key) {
            return new Plan(List.of(), 0, Texts.tr(key));
        }
    }

    /** Valide un panier entier : refus total à la première ligne invalide ; les lignes d'un même article se cumulent. */
    private Plan plan(UUID buyer, List<CartLine> lines) {
        if (lines.isEmpty()) {
            return Plan.refused("shop.error.empty");
        }
        if (lines.size() > ShopConfig.maxCartLines()) {
            return Plan.refused("shop.error.too_many_lines");
        }
        Map<String, Long> merged = new LinkedHashMap<>();
        for (CartLine l : lines) {
            if (l == null || l.articleId() == null || l.count() < 1 || l.count() > MAX_LINE_COUNT) {
                return Plan.refused("shop.error.bad_quantity");
            }
            merged.merge(l.articleId(), (long) l.count(), Long::sum);
        }
        ShopLedger ledger = ledger();
        LocalDate day = today();
        long now = now();
        List<Entry> entries = new ArrayList<>();
        long total = 0;
        for (Map.Entry<String, Long> m : merged.entrySet()) {
            if (m.getValue() > MAX_LINE_COUNT) {
                return Plan.refused("shop.error.bad_quantity");
            }
            int count = m.getValue().intValue();
            Optional<Article> found = catalog.article(m.getKey());
            if (found.isEmpty()) {
                return Plan.refused("shop.error.unknown");
            }
            Article a = found.get();
            if (!a.buyable() || !BuiltInRegistries.ITEM.containsKey(a.item())) {
                return Plan.refused("shop.error.not_for_sale");
            }
            if (!visibleTo(buyer, a)) {
                return Plan.refused("shop.error.hidden");
            }
            OptionalLong stock = remainingStock(a);
            if (stock.isPresent() && stock.getAsLong() < count) {
                return Plan.refused("shop.error.stock");
            }
            if (a.dailyLimit().isPresent() && (long) ledger.boughtToday(day, buyer, a.id()) + count > a.dailyLimit().getAsInt()) {
                return Plan.refused("shop.error.daily_limit");
            }
            long cents;
            try {
                cents = purchases.buyQuote(a, count, now);
                total = Math.addExact(total, cents);
            } catch (ArithmeticException e) {
                return Plan.refused("shop.error.overflow");
            }
            if (total > Money.MAX_CENTS) {
                return Plan.refused("shop.error.overflow");
            }
            entries.add(new Entry(a, count, cents));
        }
        return new Plan(entries, total, null);
    }

    private static List<OrderLine> orderLines(List<Entry> entries) {
        List<OrderLine> out = new ArrayList<>();
        for (Entry e : entries) {
            out.add(new OrderLine(e.article().id(), e.article().item(), e.count(), e.cents()));
        }
        return out;
    }

    /** Les objets d'un panier, découpés en piles pleines. */
    private static List<ItemStack> goods(List<Entry> entries) {
        List<ItemStack> out = new ArrayList<>();
        for (Entry e : entries) {
            Item item = BuiltInRegistries.ITEM.get(e.article().item());
            int left = e.count();
            while (left > 0) {
                ItemStack s = new ItemStack(item);
                e.article().nbt().ifPresent(t -> s.setTag(t.copy()));
                int n = Math.min(left, s.getMaxStackSize());
                s.setCount(n);
                out.add(s);
                left -= n;
            }
        }
        return out;
    }

    public Quote quote(UUID buyer, List<CartLine> lines, long feeCents) {
        Plan p = plan(buyer, lines);
        if (p.error() != null) {
            return Quote.refused(p.error());
        }
        long fee = Math.max(0, feeCents);
        long total = p.itemsCents() + fee;
        if (total > Money.MAX_CENTS) {
            return Quote.refused(Texts.tr("shop.error.overflow"));
        }
        return new Quote(p.itemsCents(), fee, total, orderLines(p.entries()), Optional.empty());
    }

    /** L'identifiant porte le tick de la commande : {@link #orderTick} le relit. */
    private String newOrderId() {
        StringBuilder sb = new StringBuilder("C").append(Long.toString(now(), 36)).append('-');
        for (int i = 0; i < 4; i++) {
            sb.append(RANDOM_CHARS.charAt(ThreadLocalRandom.current().nextInt(RANDOM_CHARS.length())));
        }
        return sb.toString();
    }

    /** Tick où une commande de {@link #newOrderId} a été passée ; maintenant si l'identifiant ne le dit pas. */
    private long orderTick(String orderId) {
        int dash = orderId.indexOf('-');
        try {
            return dash < 2 ? now() : Long.parseLong(orderId.substring(1, dash), 36);
        } catch (NumberFormatException e) {
            return now();
        }
    }

    /** Applique le stock, le compteur du jour et la hausse du cours. */
    private void commitCounters(UUID buyer, List<Entry> entries) {
        ShopLedger ledger = ledger();
        LocalDate day = today();
        for (Entry e : entries) {
            OptionalLong stock = remainingStock(e.article());
            if (stock.isPresent()) {
                ledger.setStockOverride(e.article().id(), stock.getAsLong() - e.count());
            }
            ledger.addBought(day, buyer, e.article().id(), e.count());
            purchases.buyCommit(e.article(), e.count(), now());
        }
    }

    /** Achat direct au Comptoir : contrôles, puis débit, stock, compteur, livraison et historique dans le même appel. */
    public PurchaseResult purchase(UUID buyer, List<CartLine> lines, ItemSink sink, OrderChannel channel) {
        Plan p = plan(buyer, lines);
        if (p.error() != null) {
            return PurchaseResult.refused(p.error());
        }
        List<ItemStack> goods = goods(p.entries());
        if (!sink.canAccept(goods)) {
            return PurchaseResult.refused(Texts.tr("shop.error.no_room"));
        }
        EconomyService eco = eco();
        if (eco.balance(buyer) < p.itemsCents()) {
            return PurchaseResult.refused(Texts.tr("shop.error.insufficient"));
        }
        String id = newOrderId();
        if (p.itemsCents() > 0) {
            TxResult r = eco.debit(buyer, p.itemsCents(), TxType.SHOP_BUY, "order:" + id);
            if (!r.ok()) {
                return PurchaseResult.refused(r.error() != null ? r.error() : Texts.tr("shop.error.insufficient"));
            }
        }
        commitCounters(buyer, p.entries());
        sink.accept(goods);
        ledger().addOrder(buyer, new OrderRecord(id, System.currentTimeMillis(), channel, false, orderLines(p.entries()),
                p.itemsCents(), 0, OrderStatus.DELIVERED), ShopConfig.ordersHistory());
        int count = p.entries().stream().mapToInt(Entry::count).sum();
        return new PurchaseResult(true, id, p.itemsCents(), Texts.tr("shop.purchase.ok", count));
    }

    /**
     * Achat par terminal : débite prix et port, réserve stock et limite, rend le gabarit des objets. Le Messager livre
     * ensuite ; en cas d'échec définitif, {@link #refund}.
     */
    public Either<Reservation, Component> reserve(UUID buyer, List<CartLine> lines, long feeCents) {
        Plan p = plan(buyer, lines);
        if (p.error() != null) {
            return Either.right(p.error());
        }
        long fee = Math.max(0, feeCents);
        long total = p.itemsCents() + fee;
        if (total > Money.MAX_CENTS) {
            return Either.right(Texts.tr("shop.error.overflow"));
        }
        EconomyService eco = eco();
        if (eco.balance(buyer) < total) {
            return Either.right(Texts.tr("shop.error.insufficient"));
        }
        String id = newOrderId();
        if (p.itemsCents() > 0) {
            TxResult r = eco.debit(buyer, p.itemsCents(), TxType.SHOP_BUY, "order:" + id);
            if (!r.ok()) {
                return Either.right(r.error() != null ? r.error() : Texts.tr("shop.error.insufficient"));
            }
        }
        if (fee > 0) {
            TxResult r = eco.destroy(buyer, fee, TxType.FEE, "order:" + id);
            if (!r.ok()) {
                if (p.itemsCents() > 0) {
                    eco.credit(buyer, p.itemsCents(), TxType.SHOP_BUY, "refund:" + id);
                }
                return Either.right(r.error() != null ? r.error() : Texts.tr("shop.error.insufficient"));
            }
        }
        commitCounters(buyer, p.entries());
        List<OrderLine> ol = orderLines(p.entries());
        ledger().addOrder(buyer, new OrderRecord(id, System.currentTimeMillis(), OrderChannel.TERMINAL, false, ol,
                p.itemsCents(), fee, OrderStatus.QUEUED), ShopConfig.ordersHistory());
        return Either.left(new Reservation(id, buyer, ol, goods(p.entries()), p.itemsCents(), fee));
    }

    /** Rend prix et port (même type que la dépense, référence {@code refund:<id>}), remet stock, compteur du jour et cours. */
    public void refund(Reservation r) {
        EconomyService eco = eco();
        if (r.itemsCents() > 0) {
            eco.credit(r.buyer(), r.itemsCents(), TxType.SHOP_BUY, "refund:" + r.orderId());
        }
        if (r.feeCents() > 0) {
            eco.credit(r.buyer(), r.feeCents(), TxType.FEE, "refund:" + r.orderId());
        }
        ShopLedger ledger = ledger();
        LocalDate day = today();
        for (OrderLine l : r.lines()) {
            catalog.article(l.articleId()).ifPresent(a -> {
                OptionalLong stock = remainingStock(a);
                if (stock.isPresent()) {
                    putStock(ledger, a, stock.getAsLong() + l.count());
                }
                purchases.buyCancel(a, l.count(), orderTick(r.orderId()), now());
            });
            ledger.addBought(day, r.buyer(), l.articleId(), -l.count());
        }
        ledger.setOrderStatus(r.buyer(), r.orderId(), OrderStatus.REFUNDED);
    }

    // --- rachat ---

    /** L'article qui rachète cet objet : une correspondance stricte passe avant une correspondance par id. */
    public Optional<Article> buybackArticle(ItemStack s) {
        Article byId = null;
        for (Article a : catalog.sellable(BuiltInRegistries.ITEM.getKey(s.getItem()))) {
            if (Buyback.accepts(a, s)) {
                if (a.match() == fr.eriniumgroup.skyzer.shop.catalog.ItemMatch.STRICT) {
                    return Optional.of(a);
                }
                if (byId == null) {
                    byId = a;
                }
            }
        }
        return Optional.ofNullable(byId);
    }

    /** L'article qui rachète cet objet à ce vendeur (réputation comprise) ; {@code null} = pas de filtre de vendeur. */
    public Optional<Article> buybackFor(UUID seller, ItemStack s) {
        return buybackArticle(s).filter(a -> seller == null || visibleTo(seller, a));
    }

    /** Rachète les objets acceptés ; les autres reviennent dans {@code rejected}. N'enlève rien à personne : l'appelant retire. */
    public SaleResult sell(UUID seller, List<ItemStack> goods, long nowTick, OrderChannel channel) {
        SaleResult plan = estimate(seller, goods, nowTick);
        if (plan.sold().isEmpty()) {
            return plan;
        }
        String id = newOrderId();
        if (plan.creditedCents() > 0) {
            TxResult r = eco().credit(seller, plan.creditedCents(), TxType.SHOP_SELL, "sell:" + id);
            if (!r.ok()) {
                List<ItemStack> all = new ArrayList<>();
                goods.forEach(s -> all.add(s.copy()));
                return new SaleResult(0, all, List.of(), false);
            }
        }
        ShopLedger ledger = ledger();
        for (OrderLine l : plan.sold()) {
            Article a = catalog.article(l.articleId()).orElseThrow();
            pricer.commit(catalog.buyback(a), l.count(), nowTick);
            ledger.addSold(today(), seller, a.id(), l.count());
            Long left = ledger.stockOverride(a.id());
            if (left != null && left >= 0 && a.stock().isPresent() && left < a.stock().getAsLong()) {
                putStock(ledger, a, left + ((long) l.count() * ShopConfig.salesReturnPercent() + 99) / 100);
            }
        }
        ledger.addOrder(seller, new OrderRecord(id, System.currentTimeMillis(), channel, true, plan.sold(), plan.creditedCents(), 0,
                OrderStatus.SOLD), ShopConfig.ordersHistory());
        return plan;
    }

    /** Ce que donnerait {@link #sell} maintenant, sans rien vendre. */
    public SaleResult estimate(UUID seller, List<ItemStack> goods, long nowTick) {
        boolean limited = false;
        Map<String, Integer> counts = new LinkedHashMap<>();
        Map<String, Article> articles = new LinkedHashMap<>();
        Map<String, List<ItemStack>> stacks = new LinkedHashMap<>();
        List<ItemStack> rejected = new ArrayList<>();
        for (ItemStack s : goods) {
            if (s.isEmpty()) {
                continue;
            }
            Optional<Article> a = buybackFor(seller, s);
            if (a.isEmpty()) {
                rejected.add(s.copy());
                continue;
            }
            int have = counts.getOrDefault(a.get().id(), 0);
            int take = Math.min(s.getCount(), sellLeft(seller, a.get()).orElse(Integer.MAX_VALUE) - have);
            if (take < s.getCount()) {
                limited = true;
                rejected.add(s.copyWithCount(s.getCount() - take));
            }
            if (take > 0) {
                articles.put(a.get().id(), a.get());
                counts.put(a.get().id(), have + take);
                stacks.computeIfAbsent(a.get().id(), k -> new ArrayList<>()).add(s.copyWithCount(take));
            }
        }
        long credited = 0;
        List<OrderLine> sold = new ArrayList<>();
        for (Map.Entry<String, Integer> e : counts.entrySet()) {
            Article listed = articles.get(e.getKey());
            Article a = catalog.buyback(listed);
            long cents = pricer.quote(a, e.getValue(), nowTick);
            // rien à gagner (cours trop bas pour un centime, ou objet vendu gratuitement) : le joueur garde ses objets
            if (cents < 0 || cents > Money.MAX_CENTS - credited || (cents == 0 && (a != listed || listed.sellPrice().orElse(0) > 0))) {
                rejected.addAll(stacks.get(e.getKey()));
                continue;
            }
            credited += cents;
            sold.add(new OrderLine(a.id(), a.item(), e.getValue(), cents));
        }
        return new SaleResult(credited, rejected, sold, limited);
    }

    // --- Comptoirs posés, historique ---

    public void registerComptoir(GlobalPos p) {
        ledger().addComptoir(p);
    }

    public void unregisterComptoir(GlobalPos p) {
        ledger().removeComptoir(p);
    }

    public Set<GlobalPos> comptoirs() {
        return ledger().comptoirs();
    }

    /** {@value #ORDERS_PAGE} commandes par page, plus récente d'abord. */
    public List<OrderRecord> orders(UUID player, int page) {
        List<OrderRecord> all = ledger().orders(player);
        int from = Math.max(0, page) * ORDERS_PAGE;
        if (from >= all.size()) {
            return List.of();
        }
        return List.copyOf(all.subList(from, Math.min(all.size(), from + ORDERS_PAGE)));
    }

    public void setOrderStatus(UUID player, String orderId, OrderStatus s) {
        ledger().setOrderStatus(player, orderId, s);
    }
}
