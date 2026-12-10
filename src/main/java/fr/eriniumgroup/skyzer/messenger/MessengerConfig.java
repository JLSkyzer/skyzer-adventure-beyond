package fr.eriniumgroup.skyzer.messenger;

import java.util.List;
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
        ENABLED = b.comment("Active les Messagers et leurs terminaux.").define("enabled", true);
        b.comment("Base de temps des vols : le temps de jeu (ticks). Il est FIGE serveur arrete : un arret de",
                "maintenance ne livre rien d'un coup et ne double rien (reglage informatif, non modifiable).")
                .define("timeBase", "game_time");
        SPEED = b.comment("Vitesse d'un Messager, en blocs par seconde.").defineInRange("speedBlocksPerSecond", 8.0, 0.5, 1000.0);
        MAX_LEG_SECONDS = b.comment("Duree maximale d'une jambe (aller ou retour), en secondes, hors supplement inter-dimension.")
                .defineInRange("maxLegSeconds", 300, 5, 86400);
        FEE_FIXED = b.comment("Frais de port fixes, en centimes.").defineInRange("feeFixedCents", 100L, 0L, 100_000_000L);
        FEE_PER_100 = b.comment("Frais de port par 100 blocs, en centimes.").defineInRange("feeCentsPer100Blocks", 10L, 0L, 100_000_000L);
        INTERDIM_EXTRA_SECONDS = b.comment("Supplement de duree d'une jambe entre deux dimensions, en secondes.")
                .defineInRange("interDimExtraSeconds", 60, 0, 86400);
        INTERDIM_FEE = b.comment("Supplement de frais entre deux dimensions, en centimes.")
                .defineInRange("interDimFeeCents", 500L, 0L, 100_000_000L);
        INTERDIM_PAIRS = b.comment("Surcharges par paire de dimensions, lignes 'dimA|dimB|secondes|centimes' (paire non ordonnee).")
                .defineListAllowEmpty("interDimPairs", List.of(), o -> o instanceof String);
        BASE_CARGO_STACKS = b.comment("Piles d'objets qu'un Messager emporte en un voyage (soute de base).")
                .defineInRange("baseCargoStacks", 9, 1, 54);
        MAX_QUEUE = b.comment("Commandes ou expeditions en attente par terminal.").defineInRange("maxQueuePerTerminal", 16, 1, 256);
        REMOVED_GRACE_SECONDS = b.comment("Delai pour reposer un terminal demonte (temps de jeu, en secondes). Ensuite les",
                        "voyages en file sont rembourses et les livraisons en attente vont au Relais postal.")
                .defineInRange("removedTerminalGraceSeconds", 600, 0, 604800);
        STEP_INTERVAL = b.comment("Intervalle de simulation des vols, en ticks.").defineInRange("stepIntervalTicks", 20, 5, 200);
        TRACK_RADIUS = b.comment("Rayon (blocs) autour d'un joueur dans lequel les trajectoires lui sont envoyees pour l'affichage.")
                .defineInRange("trackRadiusBlocks", 160, 32, 1024);
        SPEED_MULTIPLIERS = b.comment("Multiplicateur de vitesse des ameliorations Vitesse, paliers 1 a 3.")
                .defineList("speedMultipliers", List.of(1.5, 2.0, 3.0), o -> o instanceof Double d && d > 0);
        CARGO_STACKS = b.comment("Piles par voyage des ameliorations Soute, paliers 1 a 3.")
                .defineList("cargoStacks", List.of(18, 27, 36), o -> o instanceof Integer i && i >= 1);
        SWARM_MAX = b.comment("Nombre maximal de Messagers d'un terminal avec les ameliorations Essaim.")
                .defineInRange("swarmMaxMessengers", 4, 1, 16);
        DIM_JUMP_PERCENT = b.comment("Part de la penalite inter-dimension conservee avec le Saut dimensionnel, en pourcent.")
                .defineInRange("dimJumpPercent", 50, 0, 100);
        AUTO_CAPACITY = b.comment("Reserve d'energie d'un terminal automatique, en FE.")
                .defineInRange("autoEnergyCapacity", 100_000, 0, 100_000_000);
        AUTO_MAX_RECEIVE = b.comment("Energie recue au plus par tick, en FE.")
                .defineInRange("autoEnergyMaxReceive", 1_000, 1, 100_000_000);
        AUTO_PER_TRIP = b.comment("Energie consommee par voyage d'un terminal automatique, en FE.")
                .defineInRange("autoEnergyPerTrip", 2_000, 0, 100_000_000);
        AUTO_STEP_TICKS = b.comment("Intervalle de la logique des terminaux automatiques, en ticks.")
                .defineInRange("autoStepTicks", 20, 5, 200);
        b.pop();
    }

    public static boolean enabled() {
        try {
            return ENABLED.get();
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
