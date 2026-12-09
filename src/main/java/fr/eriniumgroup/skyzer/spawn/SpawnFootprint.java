package fr.eriniumgroup.skyzer.spawn;

import fr.eriniumgroup.skyzer.schem.SchemFile;
import fr.eriniumgroup.skyzer.schem.SchemLibrary;
import fr.eriniumgroup.skyzer.schem.terrain.TerrainApplier;
import fr.eriniumgroup.skyzer.schem.terrain.TerrainShaper;

import java.util.Optional;

/** Emprise du {@code .schem} du spawn, au pas d'un bloc, pour le choix de l'emplacement. */
public final class SpawnFootprint {

    private SpawnFootprint() {}

    public static Optional<SchemFile> file() {
        return SchemLibrary.get(SpawnConfig.SCHEM.get());
    }

    /** Masque {@code [x][z]} (indices du fichier) ; demi-largeur déduite de la largeur du fichier. */
    public static boolean[][] mask(SchemFile f) {
        return TerrainShaper.footprint(f, TerrainApplier.solIndexY(f));
    }

    public static int half(SchemFile f) {
        return (Math.max(f.width(), f.length()) - 1) / 2;
    }
}
