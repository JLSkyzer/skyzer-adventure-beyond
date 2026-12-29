package fr.eriniumgroup.skyzer.warehouse;

import net.minecraftforge.common.ForgeConfigSpec;

/** Réglages de l'Entrepôt (section {@code warehouse} du fichier serveur). */
public final class WarehouseConfig {

    private static ForgeConfigSpec.BooleanValue ENABLED;
    private static ForgeConfigSpec.IntValue ENERGY_CAPACITY, ENERGY_RECEIVE, ENERGY_PER_BLOCK, ENERGY_PER_LEVEL, ENERGY_PER_GESTURE,
            TRACK_RADIUS, PICKUP_SECONDS, BLOCKED_SECONDS, TIDY_SECONDS;
    private static ForgeConfigSpec.DoubleValue SLOW_FACTOR;

    private WarehouseConfig() {}

    public static void define(ForgeConfigSpec.Builder b) {
        b.push("warehouse");
        ENABLED = b.comment("Enables the Warehouse: robots, Hub and rack interactions.").define("enabled", true);
        ENERGY_CAPACITY = b.comment("Energy stored by a Garage (FE).").defineInRange("garageCapacity", 1_000_000, 1_000, Integer.MAX_VALUE);
        ENERGY_RECEIVE = b.comment("Energy a Garage accepts per tick (FE).").defineInRange("garageMaxReceive", 10_000, 1, Integer.MAX_VALUE);
        ENERGY_PER_BLOCK = b.comment("Energy to roll one block (FE).").defineInRange("energyPerBlock", 20, 0, 1_000_000);
        ENERGY_PER_LEVEL = b.comment("Energy to raise or lower the mast by one block (FE).").defineInRange("energyPerMastLevel", 20, 0, 1_000_000);
        ENERGY_PER_GESTURE = b.comment("Energy to take or put an item (FE).").defineInRange("energyPerGesture", 100, 0, 1_000_000);
        SLOW_FACTOR = b.comment("Without energy, robots never stop: every move takes this many times longer.").defineInRange("slowFactor", 4.0, 1.0, 20.0);
        TRACK_RADIUS = b.comment("Radius (blocks) around a player within which robots are sent to them for display.")
                .defineInRange("trackRadiusBlocks", 96, 16, 512);
        PICKUP_SECONDS = b.comment("Time during which only the player who asked can take the items from the Hub or the Deposit Terminal, in seconds.")
                .defineInRange("hubPickupSeconds", 300, 0, 86_400);
        TIDY_SECONDS = b.comment("Items left untouched in a Hub for this many seconds go back to the racks. 0: never.")
                .defineInRange("hubTidySeconds", 1200, 0, 86_400);
        BLOCKED_SECONDS = b.comment("A robot whose delivery is blocked (cut rail, full Hub) brings the items back to the racks after this many seconds.")
                .defineInRange("blockedDeliverySeconds", 120, 10, 86_400);
        b.pop();
    }

    private static <T> T read(ForgeConfigSpec.ConfigValue<T> v, T def) {
        try {
            return v == null ? def : v.get();
        } catch (IllegalStateException e) {
            return def; // configuration pas encore chargée
        }
    }

    public static boolean enabled() {
        return read(ENABLED, true);
    }

    public static int energyCapacity() {
        return read(ENERGY_CAPACITY, 1_000_000);
    }

    public static int energyReceive() {
        return read(ENERGY_RECEIVE, 10_000);
    }

    public static int energyPerBlock() {
        return read(ENERGY_PER_BLOCK, 20);
    }

    public static int energyPerLevel() {
        return read(ENERGY_PER_LEVEL, 20);
    }

    public static int energyPerGesture() {
        return read(ENERGY_PER_GESTURE, 100);
    }

    public static double slowFactor() {
        return read(SLOW_FACTOR, 4.0);
    }

    public static int trackRadius() {
        return read(TRACK_RADIUS, 96);
    }

    public static int blockedTicks() {
        return read(BLOCKED_SECONDS, 120) * 20;
    }

    /** 0 : jamais. */
    public static int hubTidyTicks() {
        return read(TIDY_SECONDS, 1200) * 20;
    }

    public static int pickupTicks() {
        return read(PICKUP_SECONDS, 300) * 20;
    }
}
