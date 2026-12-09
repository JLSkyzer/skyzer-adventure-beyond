package fr.eriniumgroup.skyzer.spawn.site;

/** Biome de la colonne, sans générer de chunk. */
@FunctionalInterface
public interface BiomeSampler {
    /** Vrai pour un océan, un océan profond ou une rivière. */
    boolean isWater(int x, int z);
}
