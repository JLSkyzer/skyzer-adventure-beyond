package fr.eriniumgroup.skyzer.space.equipment;

/** Règles de respiration et de protection, sans aucun type de Minecraft. */
public final class EquipmentRules {

    public record OxygenState(boolean mask, boolean harness, boolean fullSuit, long tankA, long tankB, long capA, long capB) {}

    private EquipmentRules() {}

    public static boolean canBreathe(OxygenState s) {
        return s.mask() && s.harness() && s.fullSuit() && (s.tankA() > 0 || s.tankB() > 0);
    }

    public static long breathableAmount(OxygenState s) {
        return s.mask() && s.harness() ? s.tankA() + s.tankB() : 0;
    }

    public static long breathableCapacity(OxygenState s) {
        return s.capA() + s.capB();
    }

    /** Réservoir à vider : 0 (A) puis 1 (B), -1 si tout est vide. */
    public static int drawIndex(long tankA, long tankB) {
        return tankA > 0 ? 0 : tankB > 0 ? 1 : -1;
    }

    public static boolean consumesThisTick(long gameTime, int interval) {
        return gameTime % interval == 0;
    }

    /** Millibuckets passant de la réserve au réservoir en une fois. */
    public static long transfer(long reserve, long amount, long capacity, long rate) {
        return Math.max(0, Math.min(Math.min(reserve, capacity - amount), rate));
    }

    public static int coldLevel(boolean fullFreezeSuit, boolean thermalPadding, boolean fullFusionSuit) {
        return fullFusionSuit ? 3 : !fullFreezeSuit ? 0 : thermalPadding ? 2 : 1;
    }

    public static boolean heatProtected(boolean fullHeatSuit, boolean fullAnySuit, boolean thermalPadding) {
        return fullHeatSuit || (fullAnySuit && thermalPadding);
    }
}
