package fr.eriniumgroup.skyzer.spawn.site;

/** Hauteur du terrain naturel, sans générer de chunk. */
@FunctionalInterface
public interface HeightSampler {
    /** Y du dernier bloc solide de la colonne. */
    int groundY(int x, int z);
}
