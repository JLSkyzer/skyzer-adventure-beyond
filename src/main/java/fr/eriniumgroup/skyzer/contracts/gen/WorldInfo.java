package fr.eriniumgroup.skyzer.contracts.gen;

import java.util.Map;
import java.util.Set;

/** Ce que le monde peut générer, par dimension. */
public record WorldInfo(Map<String, DimensionInfo> dimensions, Map<String, Set<String>> biomeSpawns,
                        Map<String, Set<String>> structureSpawns, Map<String, EntityInfo> entities,
                        Set<String> registeredBiomes, Set<String> registeredStructures) {

    public record DimensionInfo(Set<String> biomes, Map<String, Set<String>> structureSets, Set<String> naturalBlocks) {}

    /**
     * @param health points de vie à l'apparition
     * @param share  plus grande part des apparitions de sa famille dans un biome (0 à 1) ; 1 : inconnue
     */
    public record EntityInfo(String category, boolean boss, double health, double share) {}
}
