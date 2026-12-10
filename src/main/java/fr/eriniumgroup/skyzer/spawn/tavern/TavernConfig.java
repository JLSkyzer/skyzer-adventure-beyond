package fr.eriniumgroup.skyzer.spawn.tavern;

import net.minecraftforge.common.ForgeConfigSpec;

/** Réglages de la taverne et des rumeurs. */
public final class TavernConfig {

    public static ForgeConfigSpec.IntValue MAX_EFFECT_TICKS, RUMOR_PRECISE_COST;
    public static ForgeConfigSpec.BooleanValue DEMO_EVENT, MUSIC;

    private TavernConfig() {}

    public static void define(ForgeConfigSpec.Builder b) {
        b.push("taverne");
        MAX_EFFECT_TICKS = b.comment("Durée maximale d'un effet de la taverne (ticks).").defineInRange("tavernMaxEffectTicks", 1200, 20, 6000);
        RUMOR_PRECISE_COST = b.comment("Prix d'un indice précis du Tableau des rumeurs (centimes).").defineInRange("rumorPreciseCost", 500, 0, 1_000_000);
        DEMO_EVENT = b.comment("Enregistre l'événement de démonstration skyzer_beyond:demo_event (à couper quand les vrais événements existent).").define("demoEvent", true);
        MUSIC = b.comment("Joue la musique d'ambiance dans la salle de la taverne.").define("tavernMusic", true);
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
