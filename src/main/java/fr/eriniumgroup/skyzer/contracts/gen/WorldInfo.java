package fr.eriniumgroup.skyzer.contracts.gen;

import java.util.Map;
import java.util.Set;

/** Ce que le monde peut générer, par dimension. */
public record WorldInfo(Map<String, DimensionInfo> dimensions, Map<String, Set<String>> biomeSpawns,
                        Map<String, Set<String>> structureSpawns, Map<String, EntityInfo> entities,
                        Set<String> registeredBiomes, Set<String> registeredStructures,
                        Map<String, Double> biomeShares) {

    public WorldInfo(Map<String, DimensionInfo> dimensions, Map<String, Set<String>> biomeSpawns,
                     Map<String, Set<String>> structureSpawns, Map<String, EntityInfo> entities,
                     Set<String> registeredBiomes, Set<String> registeredStructures) {
        this(dimensions, biomeSpawns, structureSpawns, entities, registeredBiomes, registeredStructures, Map.of());
    }

    /** Part du monde que couvre un biome (0 à 1), au mieux en surface ou sous terre ; 1 tant que rien n'est mesuré. */
    public double biomeShare(String biome) {
        return biomeShares.isEmpty() ? 1 : biomeShares.getOrDefault(biome, 0.0);
    }


    public record DimensionInfo(Set<String> biomes, Map<String, Set<String>> structureSets, Set<String> naturalBlocks) {}

    /**
     * @param health points de vie à l'apparition
     * @param share  plus grande part des apparitions de sa famille dans un biome (0 à 1) ; 1 : inconnue
     */
    public record EntityInfo(String category, boolean boss, double health, double share, Set<String> tags) {

        public EntityInfo(String category, boolean boss, double health, double share) {
            this(category, boss, health, share, Set.of());
        }
    }
}
