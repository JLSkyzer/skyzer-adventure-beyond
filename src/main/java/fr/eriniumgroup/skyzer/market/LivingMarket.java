package fr.eriniumgroup.skyzer.market;

import fr.eriniumgroup.skyzer.core.persistence.SkyzerData;
import fr.eriniumgroup.skyzer.shop.BuybackPricer;
import fr.eriniumgroup.skyzer.shop.PurchasePricer;
import fr.eriniumgroup.skyzer.shop.ShopService;
import fr.eriniumgroup.skyzer.shop.Trend;
import fr.eriniumgroup.skyzer.shop.TrendProvider;
import fr.eriniumgroup.skyzer.shop.catalog.Article;
import fr.eriniumgroup.skyzer.shop.catalog.ArticleMarket;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Le marché vivant (§8) : le rachat du Comptoir baisse avec le volume vendu par tout le serveur ({@link MarketMath}),
 * l'achat monte avec le volume acheté ({@link PurchaseMath}). Calcul paresseux : l'état d'un article n'avance que quand on
 * le vend ou l'achète, plus une passe périodique qui relève l'historique. Données dans {@code skyzer_beyond/market.dat} ; fil serveur seulement.
 */
public final class LivingMarket extends SavedData implements BuybackPricer, PurchasePricer, TrendProvider {

    public static final int HISTORY = 48;

    /** Relevé d'une heure de marché pour {@code /skz market}. */
    public record Snapshot(long hour, int multiplierBp, long volume) {}

    private final Map<String, MarketState> states = new LinkedHashMap<>();
    private final Map<String, PurchaseState> bought = new LinkedHashMap<>();
    private final Map<String, Deque<Snapshot>> history = new LinkedHashMap<>();
    private long lastPassHour = Long.MIN_VALUE;
    private MinecraftServer server;

    public static LivingMarket get(MinecraftServer server) {
        LivingMarket m = SkyzerData.getDoubled(server, "market", LivingMarket::load, LivingMarket::new, LivingMarket::new);
        m.server = server;
        return m;
    }

    /** Pour les GameTests : aucun article n'a encore été vendu. */
    public void resetForTests() {
        states.clear();
        bought.clear();
        history.clear();
        lastPassHour = Long.MIN_VALUE;
        setDirty();
    }

    public static long hourOf(long nowTick) {
        return Math.floorDiv(nowTick, (long) MarketConfig.marketHourTicks());
    }

    /** Réglages globaux, surchargés par ceux de l'article. */
    public static MarketParams params(Optional<Article> a) {
        MarketParams p = MarketParams.fromConfig();
        Optional<ArticleMarket> m = a.flatMap(Article::market);
        return m.map(x -> p.withOverrides(x.referenceVolume(), x.recoveryPercentPerHour(), x.floorPercent(), x.disabled(),
                        x.buyReferenceVolume(), x.buyCapPercent()))
                .orElse(p);
    }

    private MarketState stateOf(String articleId, long hour, MarketParams p) {
        MarketState s = states.get(articleId);
        return s != null ? s : MarketState.fresh(p.windowHours(), hour);
    }

    private SaleQuote simulate(Article a, int count, long nowTick) {
        MarketParams p = params(Optional.of(a));
        long hour = hourOf(nowTick);
        return MarketMath.sale(stateOf(a.id(), hour, p), count, a.sellPrice().orElse(0), hour, p);
    }

    @Override
    public long quote(Article a, int count, long nowTick) {
        return simulate(a, count, nowTick).totalCents();
    }

    @Override
    public long commit(Article a, int count, long nowTick) {
        SaleQuote q = simulate(a, count, nowTick);
        if (!params(Optional.of(a)).disabled()) {
            states.put(a.id(), q.after());
            setDirty();
        }
        return q.totalCents();
    }

    /** État avancé jusqu'à maintenant, sans le modifier. */
    private MarketState current(Article a, long nowTick, MarketParams p) {
        long hour = hourOf(nowTick);
        return MarketMath.advance(stateOf(a.id(), hour, p), hour, p);
    }

    public int multiplierBp(Article a, long nowTick) {
        MarketParams p = params(Optional.of(a));
        return p.disabled() ? MarketState.FULL : current(a, nowTick, p).multiplierBp();
    }

    public int targetBp(Article a, long nowTick) {
        MarketParams p = params(Optional.of(a));
        return p.disabled() ? MarketState.FULL
                : MarketMath.target(p.referenceVolume(), MarketMath.volume(current(a, nowTick, p)), p.floorBp());
    }

    public long windowVolume(Article a, long nowTick) {
        return MarketMath.volume(current(a, nowTick, params(Optional.of(a))));
    }

    @Override
    public Trend trend(Article a, long nowTick) {
        MarketState s = states.get(a.id());
        return s == null ? Trend.FLAT : MarketMath.trend(s, hourOf(nowTick), params(Optional.of(a)));
    }

    // --- achat ---

    private PurchaseState boughtOf(String articleId, long hour, MarketParams p) {
        PurchaseState s = bought.get(articleId);
        return s != null ? s : PurchaseState.fresh(p.windowHours(), hour);
    }

    private PurchaseMath.Purchase buying(Article a, int count, long nowTick) {
        MarketParams p = params(Optional.of(a));
        long hour = hourOf(nowTick);
        return PurchaseMath.buy(boughtOf(a.id(), hour, p), count, a.buyPrice().orElse(0), hour, p);
    }

    @Override
    public long buyQuote(Article a, int count, long nowTick) {
        return buying(a, count, nowTick).totalCents();
    }

    @Override
    public void buyCommit(Article a, int count, long nowTick) {
        if (!PurchaseMath.fixed(params(Optional.of(a)))) {
            bought.put(a.id(), buying(a, count, nowTick).after());
            setDirty();
        }
    }

    @Override
    public void buyCancel(Article a, int count, long boughtTick, long nowTick) {
        if (bought.containsKey(a.id())) {
            bought.computeIfPresent(a.id(), (k, s) ->
                    PurchaseMath.cancel(s, count, hourOf(boughtTick), hourOf(nowTick), params(Optional.of(a))));
            setDirty();
        }
    }

    public int buyMultiplierBp(Article a, long nowTick) {
        MarketParams p = params(Optional.of(a));
        long hour = hourOf(nowTick);
        return PurchaseMath.multiplier(PurchaseMath.advance(boughtOf(a.id(), hour, p), hour, p), p);
    }

    /** Volume acheté sur la fenêtre. */
    public long boughtVolume(Article a, long nowTick) {
        MarketParams p = params(Optional.of(a));
        long hour = hourOf(nowTick);
        return PurchaseMath.volume(PurchaseMath.advance(boughtOf(a.id(), hour, p), hour, p));
    }

    @Override
    public Trend buyTrend(Article a, long nowTick) {
        PurchaseState s = bought.get(a.id());
        return s == null ? Trend.FLAT : PurchaseMath.trend(s, hourOf(nowTick), params(Optional.of(a)));
    }

    /** Relevés des dernières heures, du plus ancien au plus récent. */
    public List<Snapshot> history(String articleId) {
        Deque<Snapshot> d = history.get(articleId);
        return d == null ? List.of() : new ArrayList<>(d);
    }

    /** Avance chaque article et relève son état, une fois par heure de marché au plus. */
    public void snapshotPass(long nowTick) {
        long hour = hourOf(nowTick);
        if (hour == lastPassHour) {
            return;
        }
        lastPassHour = hour;
        for (Map.Entry<String, MarketState> e : states.entrySet()) {
            Optional<Article> a = server == null ? Optional.empty()
                    : ShopService.get(server).catalog().article(e.getKey());
            MarketParams p = params(a);
            MarketState s = MarketMath.advance(e.getValue(), hour, p);
            e.setValue(s);
            Deque<Snapshot> d = history.computeIfAbsent(e.getKey(), k -> new ArrayDeque<>());
            d.addLast(new Snapshot(hour, s.multiplierBp(), MarketMath.volume(s)));
            while (d.size() > HISTORY) {
                d.removeFirst();
            }
        }
        if (!states.isEmpty()) {
            setDirty();
        }
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        CompoundTag st = new CompoundTag();
        states.forEach((id, s) -> st.put(id, s.save()));
        tag.put("States", st);
        CompoundTag bo = new CompoundTag();
        bought.forEach((id, s) -> bo.put(id, s.save()));
        tag.put("Bought", bo);
        CompoundTag hi = new CompoundTag();
        history.forEach((id, d) -> {
            ListTag l = new ListTag();
            for (Snapshot s : d) {
                CompoundTag t = new CompoundTag();
                t.putLong("H", s.hour());
                t.putInt("M", s.multiplierBp());
                t.putLong("V", s.volume());
                l.add(t);
            }
            hi.put(id, l);
        });
        tag.put("History", hi);
        tag.putLong("LastPass", lastPassHour);
        return tag;
    }

    public static LivingMarket load(CompoundTag tag) {
        LivingMarket m = new LivingMarket();
        CompoundTag st = tag.getCompound("States");
        for (String id : st.getAllKeys()) {
            m.states.put(id, MarketState.load(st.getCompound(id)));
        }
        CompoundTag bo = tag.getCompound("Bought");
        for (String id : bo.getAllKeys()) {
            m.bought.put(id, PurchaseState.load(bo.getCompound(id)));
        }
        CompoundTag hi = tag.getCompound("History");
        for (String id : hi.getAllKeys()) {
            Deque<Snapshot> d = new ArrayDeque<>();
            ListTag l = hi.getList(id, Tag.TAG_COMPOUND);
            for (int i = 0; i < l.size(); i++) {
                CompoundTag t = l.getCompound(i);
                d.addLast(new Snapshot(t.getLong("H"), t.getInt("M"), t.getLong("V")));
            }
            m.history.put(id, d);
        }
        m.lastPassHour = tag.contains("LastPass") ? tag.getLong("LastPass") : Long.MIN_VALUE;
        return m;
    }
}
