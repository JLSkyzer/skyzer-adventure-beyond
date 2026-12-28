package fr.eriniumgroup.skyzer.contracts.draw;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import fr.eriniumgroup.skyzer.contracts.gen.JsonRead;
import fr.eriniumgroup.skyzer.contracts.model.ContractPeriod;
import fr.eriniumgroup.skyzer.contracts.model.ContractType;
import fr.eriniumgroup.skyzer.contracts.model.Difficulty;
import fr.eriniumgroup.skyzer.core.progress.SkyzerOrder;

import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * {@code rewards.json} : barème par Ordre, type et difficulté (centimes, points d'XP, réputation). Aucune valeur
 * économique n'est calculée par le moteur : tout vient du fichier, y compris {@code item_value}, la part du prix de
 * rachat des objets demandés qu'un Contrat paie au moins.
 */
public final class RewardScale {

    public static final String ORDERS = "orders";

    public record Entry(long eclats, int xp, int reputation) {
        static final Entry NONE = new Entry(0, 0, 0);
    }

    private static final Map<SkyzerOrder, Map<ContractType, Integer>> DEFAULT_WEIGHTS = defaultWeights();

    private final Map<String, Map<SkyzerOrder, Map<ContractType, Map<Difficulty, Entry>>>> tables;
    private final Map<SkyzerOrder, Map<ContractType, Integer>> weights;
    private final int weeklyMultiplier;
    private final int dailyRolls;
    private final int weeklyRolls;
    private final Map<ContractType, Double> itemValue;

    private RewardScale(Map<String, Map<SkyzerOrder, Map<ContractType, Map<Difficulty, Entry>>>> tables,
                        Map<SkyzerOrder, Map<ContractType, Integer>> weights, int weeklyMultiplier, int dailyRolls,
                        int weeklyRolls, Map<ContractType, Double> itemValue) {
        this.tables = tables;
        this.weights = weights;
        this.weeklyMultiplier = weeklyMultiplier;
        this.dailyRolls = dailyRolls;
        this.weeklyRolls = weeklyRolls;
        this.itemValue = itemValue;
    }

    /** Part du prix de rachat des objets demandés que ce type de Contrat paie au moins ; 0 : le barème seul. */
    public double itemValue(ContractType type) {
        return itemValue.getOrDefault(type, 0.0);
    }

    public Entry lookup(SkyzerOrder order, ContractType type, Difficulty difficulty, ContractPeriod period) {
        return lookup(ORDERS, order, type, difficulty, period);
    }

    /** Une catégorie sans barème propre suit celui des Ordres. */
    public Entry lookup(String category, SkyzerOrder order, ContractType type, Difficulty difficulty,
                        ContractPeriod period) {
        var table = tables.containsKey(category) ? tables.get(category) : tables.get(ORDERS);
        Entry e = table.getOrDefault(order, Map.of()).getOrDefault(type, Map.of()).getOrDefault(difficulty, Entry.NONE);
        if (period == ContractPeriod.WEEKLY) {
            return new Entry(e.eclats() * weeklyMultiplier, scaled(e.xp()), scaled(e.reputation()));
        }
        return e;
    }

    private int scaled(int v) {
        return (int) Math.min(1_000_000L, (long) v * weeklyMultiplier);
    }

    public int poolRolls(ContractPeriod period) {
        return period == ContractPeriod.DAILY ? dailyRolls : weeklyRolls;
    }

    public Map<ContractType, Integer> typeWeights(SkyzerOrder order) {
        return weights.getOrDefault(order, DEFAULT_WEIGHTS.get(order));
    }

    private static Map<SkyzerOrder, Map<ContractType, Integer>> defaultWeights() {
        Map<SkyzerOrder, Map<ContractType, Integer>> m = new EnumMap<>(SkyzerOrder.class);
        m.put(SkyzerOrder.SEVE, weights(40, 30, 15, 15));
        m.put(SkyzerOrder.ENGRENAGE, weights(35, 45, 10, 10));
        m.put(SkyzerOrder.ETOILES, weights(15, 10, 30, 45));
        return m;
    }

    private static Map<ContractType, Integer> weights(int harvest, int delivery, int hunt, int explore) {
        Map<ContractType, Integer> m = new EnumMap<>(ContractType.class);
        m.put(ContractType.HARVEST, harvest);
        m.put(ContractType.DELIVERY, delivery);
        m.put(ContractType.HUNT, hunt);
        m.put(ContractType.EXPLORE, explore);
        return m;
    }

    public static RewardScale parse(JsonElement root) {
        JsonObject o = JsonRead.object(root, "rewards.json");
        Map<String, Map<SkyzerOrder, Map<ContractType, Map<Difficulty, Entry>>>> tables = new LinkedHashMap<>();
        tables.put(ORDERS, table(o));
        if (o.has("categories")) {
            for (var c : JsonRead.object(o.get("categories"), "categories").entrySet()) {
                tables.put(c.getKey(), table(JsonRead.object(c.getValue(), "categories." + c.getKey())));
            }
        }
        Map<SkyzerOrder, Map<ContractType, Integer>> weights = new EnumMap<>(SkyzerOrder.class);
        if (o.has("type_weights")) {
            for (var e : JsonRead.object(o.get("type_weights"), "type_weights").entrySet()) {
                SkyzerOrder order = order(e.getKey());
                Map<ContractType, Integer> w = new EnumMap<>(ContractType.class);
                for (var t : JsonRead.object(e.getValue(), "type_weights").entrySet()) {
                    w.put(type(t.getKey()), (int) JsonRead.integer(t.getValue(), "type_weights", 0, 1_000_000));
                }
                weights.put(order, w);
            }
        }
        int dailyRolls = 0;
        int weeklyRolls = 1;
        if (o.has("pool_rolls")) {
            JsonObject r = JsonRead.object(o.get("pool_rolls"), "pool_rolls");
            dailyRolls = (int) JsonRead.integer(r, "daily", 0, 0, 16);
            weeklyRolls = (int) JsonRead.integer(r, "weekly", 1, 0, 16);
        }
        Map<ContractType, Double> values = new EnumMap<>(Map.of(ContractType.DELIVERY, 1.5, ContractType.HARVEST, 0.5));
        if (o.has("item_value")) {
            for (var e : JsonRead.object(o.get("item_value"), "item_value").entrySet()) {
                values.put(type(e.getKey()), JsonRead.number(e.getValue(), "item_value", 0, 100));
            }
        }
        return new RewardScale(tables, weights, (int) JsonRead.integer(o, "weekly_multiplier", 5, 1, 100), dailyRolls,
                weeklyRolls, values);
    }

    private static Map<SkyzerOrder, Map<ContractType, Map<Difficulty, Entry>>> table(JsonObject o) {
        Map<SkyzerOrder, Map<ContractType, Map<Difficulty, Entry>>> out = new EnumMap<>(SkyzerOrder.class);
        for (SkyzerOrder order : SkyzerOrder.values()) {
            if (!o.has(order.id())) {
                continue;
            }
            Map<ContractType, Map<Difficulty, Entry>> types = new EnumMap<>(ContractType.class);
            for (var t : JsonRead.object(o.get(order.id()), order.id()).entrySet()) {
                Map<Difficulty, Entry> levels = new EnumMap<>(Difficulty.class);
                for (var d : JsonRead.object(t.getValue(), t.getKey()).entrySet()) {
                    JsonObject v = JsonRead.object(d.getValue(), d.getKey());
                    levels.put(difficulty(d.getKey()), new Entry(
                            JsonRead.integer(v, "eclats", 0, 0, 100_000_000_000L),
                            (int) JsonRead.integer(v, "xp", 0, 0, 1_000_000),
                            (int) JsonRead.integer(v, "reputation", 0, 0, 1_000_000)));
                }
                types.put(type(t.getKey()), levels);
            }
            out.put(order, types);
        }
        return out;
    }

    private static SkyzerOrder order(String id) {
        return SkyzerOrder.byId(id).orElseThrow(() -> new IllegalArgumentException("unknown Order: " + id));
    }

    private static ContractType type(String id) {
        return ContractType.byId(id).orElseThrow(() -> new IllegalArgumentException("unknown type: " + id));
    }

    private static Difficulty difficulty(String id) {
        for (Difficulty d : Difficulty.values()) {
            if (d.id().equals(id)) {
                return d;
            }
        }
        throw new IllegalArgumentException("unknown difficulty: " + id);
    }
}
