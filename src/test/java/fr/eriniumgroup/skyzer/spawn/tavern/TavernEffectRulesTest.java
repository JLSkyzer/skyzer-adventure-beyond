package fr.eriniumgroup.skyzer.spawn.tavern;

import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertTrue;

class TavernEffectRulesTest {

    private static ResourceLocation rl(String p) { return new ResourceLocation("minecraft", p); }

    private static final Map<ResourceLocation, List<int[]>> POTIONS = Map.of(
            rl("strength"), List.of(new int[]{0, 3600}, new int[]{0, 9600}, new int[]{1, 1800}),
            rl("speed"), List.of(new int[]{0, 3600}, new int[]{0, 9600}, new int[]{1, 1800}),
            rl("regeneration"), List.of(new int[]{0, 900}, new int[]{0, 1800}, new int[]{1, 450}));

    private static TavernEffectRules.EffectSpec spec(String id, int amp, int dur) {
        return new TavernEffectRules.EffectSpec(rl(id), amp, dur);
    }

    @Test
    void forceRefuseeAuDelaDeLaPotionForte() {
        assertTrue(TavernEffectRules.violation(spec("strength", 2, 200), POTIONS, 1200).isPresent());
        assertTrue(TavernEffectRules.violation(spec("strength", 1, 1200), POTIONS, 1200).isEmpty());
    }

    @Test
    void dureeCourte() {
        assertTrue(TavernEffectRules.violation(spec("speed", 0, 1201), POTIONS, 1200).isPresent());
    }

    @Test
    void effetSansPotionRefuse() {
        assertTrue(TavernEffectRules.violation(spec("haste", 0, 100), POTIONS, 1200).isPresent());
    }

    @Test
    void regenerationI() {
        assertTrue(TavernEffectRules.violation(spec("regeneration", 1, 451), POTIONS, 1200).isPresent());
        assertTrue(TavernEffectRules.violation(spec("regeneration", 0, 400), POTIONS, 1200).isEmpty());
    }
}
