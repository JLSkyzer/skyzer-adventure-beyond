package fr.eriniumgroup.skyzer.dev;

import net.minecraft.core.BlockPos;

/**
 * Emplacements du film lot4 (monde plat, sol d'herbe à y = -61), communs au scénario (client) et à la préparation
 * (serveur). Chaque Étal et son coffre restent dans un même chunk (exigence de l'Étal), loin de la zone du spawn.
 */
final class Lot4Plan {

    static final BlockPos ETAL_LYRA = new BlockPos(3, -60, 404);
    static final BlockPos ETAL_DEV = new BlockPos(7, -60, 404);
    static final BlockPos ETAL_ORIN = new BlockPos(11, -60, 404);
    static final BlockPos TABLEAU = new BlockPos(22, -59, 404);
    static final BlockPos PLAQUE = new BlockPos(25, -59, 404);
    static final BlockPos PANTHEON = new BlockPos(36, -59, 406);

    private Lot4Plan() {}
}
