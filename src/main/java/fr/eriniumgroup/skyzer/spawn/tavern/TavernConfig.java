package fr.eriniumgroup.skyzer.spawn.tavern;

import net.minecraftforge.common.ForgeConfigSpec;

/** Réglages de la taverne et des rumeurs. */
public final class TavernConfig {

    public static ForgeConfigSpec.IntValue MAX_EFFECT_TICKS, RUMOR_PRECISE_COST;
    public static ForgeConfigSpec.BooleanValue DEMO_EVENT, MUSIC;

    private TavernConfig() {}

    public static void define(ForgeConfigSpec.Builder b) {
        b.push("taverne");
        MAX_EFFECT_TICKS = b.comment("Longest tavern effect (ticks).").defineInRange("tavernMaxEffectTicks", 1200, 20, 6000);
        RUMOR_PRECISE_COST = b.comment("Price of a precise hint on the Rumour Board (cents).").defineInRange("rumorPreciseCost", 500, 0, 1_000_000);
        DEMO_EVENT = b.comment("Registers the demo event skyzer_beyond:demo_event (for tests only: players see it on the Pylon).").define("demoEvent", false);
        MUSIC = b.comment("Plays ambient music in the tavern.").define("tavernMusic", true);
        b.pop();
    }

    public static int maxEffectTicks() {
        try {
            return MAX_EFFECT_TICKS.get();
        } catch (IllegalStateException e) {
            return TavernCatalog.DEFAULT_MAX_TICKS;
        }
    }
}
