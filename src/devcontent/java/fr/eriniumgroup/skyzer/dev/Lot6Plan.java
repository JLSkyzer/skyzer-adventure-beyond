package fr.eriniumgroup.skyzer.dev;

import net.minecraft.core.BlockPos;

import java.util.List;

/**
 * Emplacements du film lot6 (monde plat neuf, sol à y = -61, joueur debout à y = -60), communs au scénario et à la
 * préparation. Tout est à plus de 900 blocs de l'origine : loin du spawn protégé du mod.
 */
final class Lot6Plan {

    static final BlockPos MATERIAUX = new BlockPos(1000, -60, 1000);
    static final BlockPos PORTE = new BlockPos(1030, -60, 1000);
    static final BlockPos SOCLE = PORTE.offset(2, 0, -1);
    static final BlockPos SENTINELLES = new BlockPos(1060, -60, 1004);
    /** Coin d'ancrage de la géode : la géode vanilla se développe vers +x, +y, +z (environ 5 blocs). */
    static final BlockPos GEODE = new BlockPos(1090, -48, 1000);

    /** Ordre des familles : l'ordre des Gardiens. */
    static final List<String> FAMILLES = List.of("seve", "engrenage", "etoiles");

    /** Fusion : face du noyau tournée au nord, le cube s'étend vers le sud. */
    static final BlockPos NOYAU = new BlockPos(1300, -59, 1510);
    static final BlockPos RELIQUES = new BlockPos(1340, -60, 1500);

    static BlockPos petite(int famille) {
        return new BlockPos(1000 + 90 * famille - 18, -61, 1100);
    }

    static BlockPos moyenne(int famille) {
        return new BlockPos(1000 + 90 * famille + 14, -61, 1100);
    }

    /** Grand complexe : le cœur d'arène est à cette position, au niveau du sol. */
    static BlockPos complexe(int famille) {
        return new BlockPos(1000 + 90 * famille, -61, 1200);
    }

    private Lot6Plan() {}
}
