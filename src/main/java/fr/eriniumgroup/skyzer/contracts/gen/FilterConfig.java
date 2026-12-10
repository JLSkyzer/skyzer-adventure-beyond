package fr.eriniumgroup.skyzer.contracts.gen;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import fr.eriniumgroup.skyzer.core.progress.SkyzerOrder;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/** {@code config/skyzer_beyond/contracts/filters.json}. */
public record FilterConfig(Set<String> blacklistItems, Set<String> blacklistBlocks, Set<String> blacklistEntities,
                           Set<String> blacklistBiomes, Set<String> blacklistStructures, Set<String> blacklistMods,
                           Set<String> blacklistTags, List<Pattern> blacklistRegex, List<String> forbiddenWords,
                           Set<String> allowedDimensions, Map<String, Integer> modActs, int defaultAct,
                           Map<String, Integer> dimensionActs, Map<SkyzerOrder, Set<String>> orderMods,
                           Set<String> naturalBlocks, Set<String> naturalBlockTags, Set<String> spawnerEntities,
                           Map<String, List<String>> bossSummons, Set<String> bossExtra,
                           Map<String, String> bossDimensions, Set<String> extraFindableEntities) {

    /** La même configuration limitée à certaines dimensions (calcul des Actes). */
    FilterConfig restricted(Set<String> dimensions, Set<String> spawners, Set<String> extraFindable) {
        return new FilterConfig(blacklistItems, blacklistBlocks, blacklistEntities, blacklistBiomes,
                blacklistStructures, blacklistMods, blacklistTags, blacklistRegex, forbiddenWords, dimensions, modActs,
                defaultAct, dimensionActs, orderMods, naturalBlocks, naturalBlockTags, spawners, bossSummons, bossExtra,
                bossDimensions, extraFindable);
    }

    public static FilterConfig parse(JsonElement root) {
        JsonObject o = JsonRead.object(root, "filters.json");
        List<Pattern> regex = new ArrayList<>();
        for (String r : JsonRead.strings(o, "blacklist_regex")) {
            try {
                regex.add(Pattern.compile(r));
            } catch (PatternSyntaxException e) {
                throw new IllegalArgumentException("blacklist_regex : expression invalide " + r);
            }
        }
        Map<SkyzerOrder, Set<String>> orders = new EnumMap<>(SkyzerOrder.class);
        if (o.has("order_mods")) {
            for (var e : JsonRead.object(o.get("order_mods"), "order_mods").entrySet()) {
                SkyzerOrder order = SkyzerOrder.byId(e.getKey())
                        .orElseThrow(() -> new IllegalArgumentException("order_mods : Ordre inconnu " + e.getKey()));
                orders.put(order, new LinkedHashSet<>(JsonRead.strings(e.getValue(), "order_mods")));
            }
        }
        Map<String, List<String>> summons = new LinkedHashMap<>();
        if (o.has("boss_summons")) {
            for (var e : JsonRead.object(o.get("boss_summons"), "boss_summons").entrySet()) {
                summons.put(e.getKey(), JsonRead.strings(e.getValue(), "boss_summons"));
            }
        }
        Map<String, String> bossDims = new LinkedHashMap<>();
        if (o.has("boss_dimensions")) {
            JsonRead.object(o.get("boss_dimensions"), "boss_dimensions").entrySet()
                    .forEach(e -> bossDims.put(e.getKey(), JsonRead.string(e.getValue(), "boss_dimensions")));
        }
        return new FilterConfig(JsonRead.stringSet(o, "blacklist_items"), JsonRead.stringSet(o, "blacklist_blocks"),
                JsonRead.stringSet(o, "blacklist_entities"), JsonRead.stringSet(o, "blacklist_biomes"),
                JsonRead.stringSet(o, "blacklist_structures"), JsonRead.stringSet(o, "blacklist_mods"),
                JsonRead.stringSet(o, "blacklist_tags"), List.copyOf(regex), JsonRead.strings(o, "forbidden_words"),
                JsonRead.stringSet(o, "allowed_dimensions"), JsonRead.intMap(o, "mod_acts", 1, 3),
                (int) JsonRead.integer(o, "default_act", 1, 1, 3), JsonRead.intMap(o, "dimension_acts", 1, 3), orders,
                JsonRead.stringSet(o, "natural_blocks"), JsonRead.stringSet(o, "natural_block_tags"),
                JsonRead.stringSet(o, "spawner_entities"), summons, JsonRead.stringSet(o, "boss_extra"), bossDims,
                JsonRead.stringSet(o, "extra_findable_entities"));
    }
}
