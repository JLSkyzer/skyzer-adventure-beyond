package fr.eriniumgroup.skyzer.contracts.gen;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/** Mobs, boss, biomes, structures et dimensions réellement trouvables dans les dimensions autorisées. */
public final class FindabilitySolver {

    public record Findability(Set<String> entities, Set<String> bosses, Set<String> biomes, Set<String> structures,
                              Set<String> dimensions, Map<String, ExclusionReason> excluded) {}

    private FindabilitySolver() {}

    public static Findability solve(ContentSnapshot s, FilterConfig cfg, Predicate<String> itemObtainable) {
        WorldInfo w = s.world();
        Set<String> dimensions = new LinkedHashSet<>();
        Set<String> biomes = new LinkedHashSet<>();
        Set<String> structures = new LinkedHashSet<>();
        Set<String> otherBiomes = new LinkedHashSet<>();
        Set<String> otherStructures = new LinkedHashSet<>();
        for (var e : w.dimensions().entrySet()) {
            boolean allowed = cfg.allowedDimensions().contains(e.getKey());
            Set<String> b = allowed ? biomes : otherBiomes;
            Set<String> st = allowed ? structures : otherStructures;
            if (allowed) {
                dimensions.add(e.getKey());
            }
            b.addAll(e.getValue().biomes());
            e.getValue().structureSets().values().forEach(st::addAll);
        }

        Set<String> entities = new LinkedHashSet<>();
        biomes.forEach(b -> entities.addAll(w.biomeSpawns().getOrDefault(b, Set.of())));
        structures.forEach(st -> entities.addAll(w.structureSpawns().getOrDefault(st, Set.of())));
        entities.addAll(cfg.spawnerEntities());
        entities.addAll(cfg.extraFindableEntities());
        cfg.bossDimensions().forEach((boss, dim) -> {
            if (dimensions.contains(dim)) {
                entities.add(boss);
            }
        });
        for (var e : cfg.bossSummons().entrySet()) {
            if (!e.getValue().isEmpty() && e.getValue().stream().allMatch(itemObtainable)) {
                entities.add(e.getKey());
            }
        }
        entities.retainAll(w.entities().keySet());

        Set<String> bosses = new LinkedHashSet<>();
        for (String id : entities) {
            if (isBoss(w, cfg, id)) {
                bosses.add(id);
            }
        }

        Map<String, ExclusionReason> excluded = new LinkedHashMap<>();
        for (String id : w.entities().keySet()) {
            if (isBoss(w, cfg, id) && !bosses.contains(id)) {
                excluded.put(id, ExclusionReason.NOT_FINDABLE);
            }
        }
        for (String b : w.registeredBiomes()) {
            if (!biomes.contains(b) && !otherBiomes.contains(b)) {
                excluded.put(b, ExclusionReason.NOT_GENERATED);
            }
        }
        for (String b : otherBiomes) {
            if (!biomes.contains(b)) {
                excluded.put(b, ExclusionReason.DIMENSION_NOT_ALLOWED);
            }
        }
        for (String st : w.registeredStructures()) {
            if (!structures.contains(st) && !otherStructures.contains(st)) {
                excluded.put(st, ExclusionReason.NOT_GENERATED);
            }
        }
        for (String st : otherStructures) {
            if (!structures.contains(st)) {
                excluded.put(st, ExclusionReason.DIMENSION_NOT_ALLOWED);
            }
        }
        for (String d : w.dimensions().keySet()) {
            if (!dimensions.contains(d)) {
                excluded.put(d, ExclusionReason.DIMENSION_NOT_ALLOWED);
            }
        }
        return new Findability(entities, bosses, biomes, structures, dimensions, excluded);
    }

    private static boolean isBoss(WorldInfo w, FilterConfig cfg, String id) {
        WorldInfo.EntityInfo info = w.entities().get(id);
        return (info != null && info.boss()) || cfg.bossExtra().contains(id);
    }
}
