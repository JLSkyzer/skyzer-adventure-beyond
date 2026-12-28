package fr.eriniumgroup.skyzer.contracts.gen;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.LinkedHashMap;
import java.util.Map;

/** {@code config/skyzer_beyond/contracts/difficulty.json}. */
public record DifficultyConfig(Map<Integer, Integer> dailyByDepth, int weeklyMultiplier, int huntDaily, int huntWeekly,
                               Map<String, Integer> itemOverrides, Map<String, Double> modMultipliers,
                               Map<String, Integer> rarityDepthBonus, int lootOnlyDepthBonus,
                               int huntMediumHealth, int huntHardHealth, int huntMaxHealth, double huntRareShare,
                               Origins origins, double biomeCommonShare, double biomeRareShare) {

    public static DifficultyConfig parse(JsonElement root) {
        JsonObject o = JsonRead.object(root, "difficulty.json");
        Map<Integer, Integer> byDepth = new LinkedHashMap<>(Map.of(0, 32, 1, 16, 2, 8, 3, 4, 4, 2));
        for (var e : JsonRead.intMap(o, "daily_by_depth", 1, 100_000).entrySet()) {
            if (!e.getKey().matches("[0-4]")) {
                throw new IllegalArgumentException("daily_by_depth: depth 0 to 4 expected");
            }
            byDepth.put(Integer.parseInt(e.getKey()), e.getValue());
        }
        Map<String, Double> mods = new LinkedHashMap<>();
        if (o.has("mod_multipliers")) {
            JsonRead.object(o.get("mod_multipliers"), "mod_multipliers").entrySet().forEach(
                    e -> mods.put(e.getKey(), JsonRead.number(e.getValue(), "mod_multipliers", 0.01, 100)));
        }
        return new DifficultyConfig(byDepth, (int) JsonRead.integer(o, "weekly_multiplier", 4, 1, 100),
                (int) JsonRead.integer(o, "hunt_daily", 10, 1, 10_000),
                (int) JsonRead.integer(o, "hunt_weekly", 30, 1, 10_000),
                JsonRead.intMap(o, "item_overrides", 1, 100_000), mods,
                JsonRead.intMap(o, "rarity_depth_bonus", 0, 8),
                (int) JsonRead.integer(o, "loot_only_depth_bonus", 4, 0, 8),
                (int) JsonRead.integer(o, "hunt_medium_health", 40, 1, 1_000_000),
                (int) JsonRead.integer(o, "hunt_hard_health", 100, 1, 1_000_000),
                (int) JsonRead.integer(o, "hunt_max_health", 300, 1, 1_000_000),
                o.has("hunt_rare_share") ? JsonRead.number(o.get("hunt_rare_share"), "hunt_rare_share", 0, 1) : 0.02,
                Origins.parse(o), share(o, "biome_common_share", 0.02), share(o, "biome_rare_share", 0.004));
    }

    private static double share(JsonObject o, String key, double def) {
        return o.has(key) ? JsonRead.number(o.get(key), key, 0, 1) : def;
    }
}
