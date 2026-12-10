package fr.eriniumgroup.skyzer.fusion;

import net.minecraftforge.common.ForgeConfigSpec;

/** Réglages serveur de la Fusion (section {@code [fusion]}). Lecture sûre avant chargement. */
public final class FusionConfig {

    public static ForgeConfigSpec.IntValue MANA_CAPACITY;
    public static ForgeConfigSpec.IntValue ENERGY_CAPACITY;
    public static ForgeConfigSpec.IntValue ENERGY_INPUT;
    public static ForgeConfigSpec.DoubleValue KINETIC_STRESS_IMPACT;

    private FusionConfig() {}

    public static void define(ForgeConfigSpec.Builder b) {
        b.push("fusion");
        MANA_CAPACITY = b.comment("Mana gardé par un port de mana.").defineInRange("manaCapacity", 1_000_000, 1000, 100_000_000);
        ENERGY_CAPACITY = b.comment("FE gardés par un port d'énergie.").defineInRange("energyCapacity", 2_000_000, 1000, 100_000_000);
        ENERGY_INPUT = b.comment("FE acceptés par tick et par port.").defineInRange("energyInput", 20_000, 1, 100_000_000);
        KINETIC_STRESS_IMPACT = b.comment("Contrainte Create du port cinétique, par tour/minute.")
                .defineInRange("kineticStressImpact", 16.0, 0.0, 1024.0);
        b.pop();
    }

    public static int value(ForgeConfigSpec.IntValue v) {
        try {
            return v.get();
        } catch (IllegalStateException e) {
            return v.getDefault();
        }
    }

    public static double stressImpact() {
        try {
            return KINETIC_STRESS_IMPACT.get();
        } catch (IllegalStateException e) {
            return KINETIC_STRESS_IMPACT.getDefault();
        }
    }
}
