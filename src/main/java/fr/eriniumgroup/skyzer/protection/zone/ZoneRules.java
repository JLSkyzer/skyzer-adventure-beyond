package fr.eriniumgroup.skyzer.protection.zone;

import net.minecraft.world.level.levelgen.structure.BoundingBox;

/** Règles pures des zones. */
public final class ZoneRules {

    private ZoneRules() {}

    /** Une permission de contournement lève toutes les règles sauf {@link ZoneFlag#NO_ETAL}, jamais contournable. */
    public static boolean bypass(boolean hasBypassPermission, ZoneFlag flag) {
        return hasBypassPermission && flag != ZoneFlag.NO_ETAL;
    }

    /** Bords inclus. */
    public static boolean contains(BoundingBox box, int x, int y, int z) {
        return x >= box.minX() && x <= box.maxX() && y >= box.minY() && y <= box.maxY() && z >= box.minZ() && z <= box.maxZ();
    }
}
