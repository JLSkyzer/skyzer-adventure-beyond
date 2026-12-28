package fr.eriniumgroup.skyzer.messenger;

import java.util.List;
import fr.eriniumgroup.skyzer.economy.EconomyConfig;
import net.minecraftforge.common.ForgeConfigSpec;

/** Réglages des Messagers (section {@code messenger} du fichier serveur). */
public final class MessengerConfig {

    public static ForgeConfigSpec.BooleanValue ENABLED;
    public static ForgeConfigSpec.DoubleValue SPEED;
    public static ForgeConfigSpec.IntValue MAX_LEG_SECONDS, INTERDIM_EXTRA_SECONDS, BASE_CARGO_STACKS, MAX_QUEUE,
            STEP_INTERVAL, TRACK_RADIUS, SWARM_MAX, DIM_JUMP_PERCENT, REMOVED_GRACE_SECONDS;
    public static ForgeConfigSpec.IntValue AUTO_CAPACITY, AUTO_MAX_RECEIVE, AUTO_PER_TRIP, AUTO_STEP_TICKS;
    public static ForgeConfigSpec.ConfigValue<List<? extends Double>> SPEED_MULTIPLIERS;
    public static ForgeConfigSpec.ConfigValue<List<? extends Integer>> CARGO_STACKS;
    public static ForgeConfigSpec.LongValue FEE_FIXED, FEE_PER_100, INTERDIM_FEE;
    public static ForgeConfigSpec.ConfigValue<List<? extends String>> INTERDIM_PAIRS;

    private MessengerConfig() {}

    public static void define(ForgeConfigSpec.Builder b) {
        b.push("messenger");
        ENABLED = b.comment("Enables Messengers and their terminals.").define("enabled", true);
        b.comment("Time base of flights: game time (ticks). It is FROZEN while the server is stopped: a",
                "maintenance stop delivers nothing at once and duplicates nothing (informative setting, cannot be changed).")
                .define("timeBase", "game_time");
        SPEED = b.comment("Speed of a Messenger, in blocks per second.").defineInRange("speedBlocksPerSecond", 8.0, 0.5, 1000.0);
        MAX_LEG_SECONDS = b.comment("Maximum duration of a leg (outbound or return), in seconds, excluding the cross-dimension extra.")
                .defineInRange("maxLegSeconds", 300, 5, 86400);
        FEE_FIXED = b.comment("Fixed shipping fee, in cents.").defineInRange("feeFixedCents", 100L, 0L, 100_000_000L);
        FEE_PER_100 = b.comment("Shipping fee per 100 blocks, in cents.").defineInRange("feeCentsPer100Blocks", 10L, 0L, 100_000_000L);
        INTERDIM_EXTRA_SECONDS = b.comment("Extra duration of a leg between two dimensions, in seconds.")
                .defineInRange("interDimExtraSeconds", 60, 0, 86400);
        INTERDIM_FEE = b.comment("Extra fee between two dimensions, in cents.")
                .defineInRange("interDimFeeCents", 500L, 0L, 100_000_000L);
        INTERDIM_PAIRS = b.comment("Overrides per pair of dimensions, lines 'dimA|dimB|seconds|cents' (unordered pair).")
                .defineListAllowEmpty("interDimPairs", List.of(), o -> o instanceof String);
        BASE_CARGO_STACKS = b.comment("Item stacks a Messenger carries in one trip (base cargo).")
                .defineInRange("baseCargoStacks", 9, 1, 54);
        MAX_QUEUE = b.comment("Orders or shipments waiting per terminal.").defineInRange("maxQueuePerTerminal", 16, 1, 256);
        REMOVED_GRACE_SECONDS = b.comment("Time allowed to place a dismantled terminal again (game time, in seconds). After that,",
                        "queued trips are refunded and pending deliveries go to the Post Relay.")
                .defineInRange("removedTerminalGraceSeconds", 600, 0, 604800);
        STEP_INTERVAL = b.comment("Flight simulation interval, in ticks.").defineInRange("stepIntervalTicks", 20, 5, 200);
        TRACK_RADIUS = b.comment("Radius (blocks) around a player within which flight paths are sent to them for display.")
                .defineInRange("trackRadiusBlocks", 160, 32, 1024);
        SPEED_MULTIPLIERS = b.comment("Speed multiplier of the Speed upgrades, tiers 1 to 3.")
                .defineList("speedMultipliers", List.of(1.5, 2.0, 3.0), o -> o instanceof Double d && d > 0);
        CARGO_STACKS = b.comment("Stacks per trip of the Cargo upgrades, tiers 1 to 3.")
                .defineList("cargoStacks", List.of(18, 27, 36), o -> o instanceof Integer i && i >= 1);
        SWARM_MAX = b.comment("Maximum number of Messengers of a terminal with the Swarm upgrades.")
                .defineInRange("swarmMaxMessengers", 4, 1, 16);
        DIM_JUMP_PERCENT = b.comment("Share of the cross-dimension penalty kept with the Dimensional Jump, in percent.")
                .defineInRange("dimJumpPercent", 50, 0, 100);
        AUTO_CAPACITY = b.comment("Energy buffer of an automatic terminal, in FE.")
                .defineInRange("autoEnergyCapacity", 100_000, 0, 100_000_000);
        AUTO_MAX_RECEIVE = b.comment("Maximum energy received per tick, in FE.")
                .defineInRange("autoEnergyMaxReceive", 1_000, 1, 100_000_000);
        AUTO_PER_TRIP = b.comment("Energy used per trip of an automatic terminal, in FE.")
                .defineInRange("autoEnergyPerTrip", 2_000, 0, 100_000_000);
        AUTO_STEP_TICKS = b.comment("Interval of the automatic terminal logic, in ticks.")
                .defineInRange("autoStepTicks", 20, 5, 200);
        b.pop();
    }

    public static boolean enabled() {
        try {
            return ENABLED.get() && EconomyConfig.enabled();
        } catch (RuntimeException e) {
            return true;
        }
    }

    public static double speed() {
        try {
            return SPEED.get();
        } catch (RuntimeException e) {
            return 8.0;
        }
    }

    public static int maxLegSeconds() {
        try {
            return MAX_LEG_SECONDS.get();
        } catch (RuntimeException e) {
            return 300;
        }
    }

    public static long feeFixedCents() {
        try {
            return FEE_FIXED.get();
        } catch (RuntimeException e) {
            return 100L;
        }
    }

    public static long feeCentsPer100Blocks() {
        try {
            return FEE_PER_100.get();
        } catch (RuntimeException e) {
            return 10L;
        }
    }

    public static int interDimExtraSeconds() {
        try {
            return INTERDIM_EXTRA_SECONDS.get();
        } catch (RuntimeException e) {
            return 60;
        }
    }

    public static long interDimFeeCents() {
        try {
            return INTERDIM_FEE.get();
        } catch (RuntimeException e) {
            return 500L;
        }
    }

    @SuppressWarnings("unchecked")
    public static List<String> interDimPairs() {
        try {
            return (List<String>) INTERDIM_PAIRS.get();
        } catch (RuntimeException e) {
            return List.of();
        }
    }

    public static int baseCargoStacks() {
        try {
            return BASE_CARGO_STACKS.get();
        } catch (RuntimeException e) {
            return 9;
        }
    }

    public static int maxQueuePerTerminal() {
        try {
            return MAX_QUEUE.get();
        } catch (RuntimeException e) {
            return 16;
        }
    }

    public static long removedTerminalGraceTicks() {
        try {
            return REMOVED_GRACE_SECONDS.get() * 20L;
        } catch (RuntimeException e) {
            return 600 * 20L;
        }
    }

    public static int stepIntervalTicks() {
        try {
            return STEP_INTERVAL.get();
        } catch (RuntimeException e) {
            return 20;
        }
    }

    public static int trackRadiusBlocks() {
        try {
            return TRACK_RADIUS.get();
        } catch (RuntimeException e) {
            return 160;
        }
    }

    public static double[] speedMultipliers() {
        double[] out = {1.5, 2.0, 3.0};
        try {
            List<? extends Number> l = SPEED_MULTIPLIERS.get();
            for (int i = 0; i < Math.min(3, l.size()); i++) {
                out[i] = l.get(i).doubleValue();
            }
        } catch (RuntimeException e) {
            return out;
        }
        return out;
    }

    public static int[] cargoStacks() {
        int[] out = {18, 27, 36};
        try {
            List<? extends Number> l = CARGO_STACKS.get();
            for (int i = 0; i < Math.min(3, l.size()); i++) {
                out[i] = l.get(i).intValue();
            }
        } catch (RuntimeException e) {
            return out;
        }
        return out;
    }

    public static int swarmMaxMessengers() {
        try {
            return SWARM_MAX.get();
        } catch (RuntimeException e) {
            return 4;
        }
    }

    public static int dimJumpPercent() {
        try {
            return DIM_JUMP_PERCENT.get();
        } catch (RuntimeException e) {
            return 50;
        }
    }

    public static int autoEnergyCapacity() {
        try {
            return AUTO_CAPACITY.get();
        } catch (RuntimeException e) {
            return 100_000;
        }
    }

    public static int autoEnergyMaxReceive() {
        try {
            return AUTO_MAX_RECEIVE.get();
        } catch (RuntimeException e) {
            return 1_000;
        }
    }

    public static int autoEnergyPerTrip() {
        try {
            return AUTO_PER_TRIP.get();
        } catch (RuntimeException e) {
            return 2_000;
        }
    }

    public static int autoStepTicks() {
        try {
            return AUTO_STEP_TICKS.get();
        } catch (RuntimeException e) {
            return 20;
        }
    }
}
