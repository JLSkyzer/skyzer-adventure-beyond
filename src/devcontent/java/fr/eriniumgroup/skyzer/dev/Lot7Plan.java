package fr.eriniumgroup.skyzer.dev;

import net.minecraft.core.BlockPos;

import java.util.List;

/**
 * Emplacements du film lot7 (monde normal, graine fixée). La scène de la faune est un plateau d'herbe posé en l'air,
 * loin du spawn protégé : fond de ciel net, et un vrai à-pic pour le Planeur.
 */
final class Lot7Plan {

    /** Dessus du plateau ({@code y} du bloc d'herbe) ; on s'y tient à {@code SOL + 1}. */
    static final int SOL = 150;
    static final BlockPos CENTRE = new BlockPos(2010, SOL, 2020);
    static final int X0 = 1980, X1 = 2044, Z0 = 1984, Z1 = 2064;

    /** Portraits : une créature tous les 5 blocs, tournée vers le sud. */
    static final List<String> CREATURES = List.of("sap_grazer", "brass_beetle", "star_moth", "sky_glider", "gleaner",
            "rupture_wraith", "crystal_prowler", "cog_mite");

    static final BlockPos PORTRAITS = new BlockPos(1992, SOL + 1, 1992);
    static final BlockPos ATELIER = new BlockPos(2000, SOL + 1, 2012);
    static final BlockPos ENCLOS = new BlockPos(2028, SOL + 1, 2012);
    static final BlockPos ENVOL = new BlockPos(1985, SOL + 1, 2032);
    static final BlockPos GLANAGE = new BlockPos(2004, SOL + 1, 2036);
    static final BlockPos ARENE = new BlockPos(2028, SOL + 1, 2048);

    /** Les neuf Ruines de monde. */
    static final List<String> RUINES = List.of("ruins/seve/small", "ruins/seve/medium", "ruins/seve/complex",
            "ruins/engrenage/small", "ruins/engrenage/medium", "ruins/engrenage/complex", "ruins/etoiles/small",
            "ruins/etoiles/medium", "ruins/etoiles/complex");
    static final List<String> NOMS_RUINES = List.of("petite Ruine de la Sève", "moyenne Ruine de la Sève",
            "grand complexe de la Sève", "petite Ruine de l'Engrenage", "moyenne Ruine de l'Engrenage",
            "grand complexe de l'Engrenage", "petite Ruine des Étoiles", "moyenne Ruine des Étoiles",
            "grand complexe des Étoiles");

    private Lot7Plan() {}
}
