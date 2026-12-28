package fr.eriniumgroup.skyzer.shop;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.saveddata.SavedData;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * État variable du Comptoir, sauvé avec le monde ({@code skyzer_beyond/shop.dat}) : stock restant, achats du jour par
 * joueur, Comptoirs posés, historique des commandes. Fil serveur seulement. Le catalogue (JSON) n'y est jamais copié.
 */
public final class ShopLedger extends SavedData {

    /** Valeur de stock qui marque « illimité » malgré un stock dans le catalogue. */
    static final long UNLIMITED = -1;
    static final int MAX_RESTOCK_DAYS = 30;

    private final Map<String, Long> stock = new HashMap<>();
    private String day = "";
    private final Map<UUID, Map<String, Integer>> bought = new HashMap<>();
    private final Map<UUID, Map<String, Integer>> sold = new HashMap<>();
    /** Dernier jour dont le réassort est fait. */
    private String restockDay = "";
    private final Set<GlobalPos> comptoirs = new LinkedHashSet<>();
    private final Map<UUID, Deque<OrderRecord>> orders = new HashMap<>();

    /** Remise à zéro du stock, des compteurs du jour et des commandes (les Comptoirs restent) : isolation des GameTests. */
    void resetForTests() {
        stock.clear();
        bought.clear();
        sold.clear();
        orders.clear();
        day = "";
        restockDay = "";
        setDirty();
    }

    // --- stock ---

    /** Stock enregistré pour l'article : absent = suit le catalogue ; {@link #UNLIMITED} = illimité. */
    Long stockOverride(String articleId) {
        return stock.get(articleId);
    }

    void setStockOverride(String articleId, Long value) {
        if (value == null) {
            stock.remove(articleId);
        } else {
            stock.put(articleId, value);
        }
        setDirty();
    }

    /** Jours de réassort dus depuis le dernier passage, {@value #MAX_RESTOCK_DAYS} au plus ; les marque comme faits. */
    int restockDays(LocalDate today) {
        if (today.toString().equals(restockDay)) {
            return 0;
        }
        long days = restockDay.isEmpty() ? 0 : ChronoUnit.DAYS.between(LocalDate.parse(restockDay), today);
        if (days < 0) {
            return 0; // horloge du serveur reculée
        }
        restockDay = today.toString();
        setDirty();
        return (int) Math.min(days, MAX_RESTOCK_DAYS);
    }

    // --- achats et ventes du jour ---

    private void rollDay(LocalDate today) {
        String d = today.toString();
        if (!d.equals(day)) {
            day = d;
            bought.clear();
            sold.clear();
            setDirty();
        }
    }

    int boughtToday(LocalDate today, UUID player, String articleId) {
        rollDay(today);
        return bought.getOrDefault(player, Map.of()).getOrDefault(articleId, 0);
    }

    int soldToday(LocalDate today, UUID player, String articleId) {
        rollDay(today);
        return sold.getOrDefault(player, Map.of()).getOrDefault(articleId, 0);
    }

    void addSold(LocalDate today, UUID player, String articleId, int n) {
        rollDay(today);
        sold.computeIfAbsent(player, k -> new HashMap<>()).merge(articleId, n, Integer::sum);
        setDirty();
    }

    void addBought(LocalDate today, UUID player, String articleId, int delta) {
        rollDay(today);
        Map<String, Integer> m = bought.computeIfAbsent(player, k -> new HashMap<>());
        int next = Math.max(0, m.getOrDefault(articleId, 0) + delta);
        if (next == 0) {
            m.remove(articleId);
        } else {
            m.put(articleId, next);
        }
        setDirty();
    }

    // --- Comptoirs ---

    boolean addComptoir(GlobalPos p) {
        boolean added = comptoirs.add(p);
        if (added) {
            setDirty();
        }
        return added;
    }

    boolean removeComptoir(GlobalPos p) {
        boolean removed = comptoirs.remove(p);
        if (removed) {
            setDirty();
        }
        return removed;
    }

    Set<GlobalPos> comptoirs() {
        return Collections.unmodifiableSet(new LinkedHashSet<>(comptoirs));
    }

    // --- historique ---

    void addOrder(UUID player, OrderRecord r, int keep) {
        Deque<OrderRecord> d = orders.computeIfAbsent(player, k -> new ArrayDeque<>());
        d.addFirst(r);
        while (d.size() > keep) {
            d.removeLast();
        }
        setDirty();
    }

    /** Plus récente d'abord. */
    List<OrderRecord> orders(UUID player) {
        return new ArrayList<>(orders.getOrDefault(player, new ArrayDeque<>()));
    }

    boolean setOrderStatus(UUID player, String orderId, OrderStatus status) {
        Deque<OrderRecord> d = orders.get(player);
        if (d == null) {
            return false;
        }
        List<OrderRecord> l = new ArrayList<>(d);
        for (int i = 0; i < l.size(); i++) {
            if (l.get(i).id().equals(orderId)) {
                l.set(i, l.get(i).withStatus(status));
                orders.put(player, new ArrayDeque<>(l));
                setDirty();
                return true;
            }
        }
        return false;
    }

    // --- sauvegarde ---

    @Override
    public CompoundTag save(CompoundTag tag) {
        CompoundTag st = new CompoundTag();
        stock.forEach(st::putLong);
        tag.put("Stock", st);
        tag.putString("Day", day);
        tag.put("Bought", saveCounts(bought));
        tag.put("Sold", saveCounts(sold));
        tag.putString("RestockDay", restockDay);
        ListTag c = new ListTag();
        for (GlobalPos p : comptoirs) {
            CompoundTag e = new CompoundTag();
            e.putString("Dim", p.dimension().location().toString());
            e.putLong("Pos", p.pos().asLong());
            c.add(e);
        }
        tag.put("Comptoirs", c);
        CompoundTag o = new CompoundTag();
        orders.forEach((player, d) -> {
            ListTag l = new ListTag();
            d.forEach(r -> l.add(r.toTag()));
            o.put(player.toString(), l);
        });
        tag.put("Orders", o);
        return tag;
    }

    private static ListTag saveCounts(Map<UUID, Map<String, Integer>> counts) {
        ListTag b = new ListTag();
        counts.forEach((player, m) -> m.forEach((article, n) -> {
            CompoundTag e = new CompoundTag();
            e.putUUID("Player", player);
            e.putString("Article", article);
            e.putInt("N", n);
            b.add(e);
        }));
        return b;
    }

    private static void loadCounts(ListTag b, Map<UUID, Map<String, Integer>> into) {
        for (int i = 0; i < b.size(); i++) {
            CompoundTag e = b.getCompound(i);
            if (e.hasUUID("Player")) {
                into.computeIfAbsent(e.getUUID("Player"), k -> new HashMap<>()).put(e.getString("Article"), e.getInt("N"));
            }
        }
    }

    public static ShopLedger load(CompoundTag tag) {
        ShopLedger s = new ShopLedger();
        CompoundTag st = tag.getCompound("Stock");
        for (String k : st.getAllKeys()) {
            s.stock.put(k, st.getLong(k));
        }
        s.day = tag.getString("Day");
        loadCounts(tag.getList("Bought", Tag.TAG_COMPOUND), s.bought);
        loadCounts(tag.getList("Sold", Tag.TAG_COMPOUND), s.sold);
        s.restockDay = tag.getString("RestockDay");
        ListTag c = tag.getList("Comptoirs", Tag.TAG_COMPOUND);
        for (int i = 0; i < c.size(); i++) {
            CompoundTag e = c.getCompound(i);
            ResourceLocation dim = ResourceLocation.tryParse(e.getString("Dim"));
            if (dim != null) {
                s.comptoirs.add(GlobalPos.of(ResourceKey.create(Registries.DIMENSION, dim), BlockPos.of(e.getLong("Pos"))));
            }
        }
        CompoundTag o = tag.getCompound("Orders");
        for (String k : o.getAllKeys()) {
            try {
                UUID player = UUID.fromString(k);
                Deque<OrderRecord> d = new ArrayDeque<>();
                ListTag l = o.getList(k, Tag.TAG_COMPOUND);
                for (int i = 0; i < l.size(); i++) {
                    d.addLast(OrderRecord.fromTag(l.getCompound(i)));
                }
                s.orders.put(player, d);
            } catch (IllegalArgumentException ignored) {
                // clé d'un joueur illisible : ignorée
            }
        }
        return s;
    }
}
