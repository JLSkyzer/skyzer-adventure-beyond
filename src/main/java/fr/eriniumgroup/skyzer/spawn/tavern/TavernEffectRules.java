package fr.eriniumgroup.skyzer.spawn.tavern;

import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Bornes des effets de la taverne : jamais plus fort ni plus long qu'une potion vanilla qui donne le même effet, et toujours courts.
 * {@code vanillaPotions} : pour chaque effet, les couples {@code [amplificateur, durée en ticks]} des potions vanilla qui le donnent.
 */
public final class TavernEffectRules {

    public record EffectSpec(ResourceLocation effect, int amplifier, int durationTicks) {}

    private TavernEffectRules() {}

    public static Optional<String> violation(EffectSpec e, Map<ResourceLocation, List<int[]>> vanillaPotions, int maxDurationTicks) {
        List<int[]> potions = vanillaPotions.get(e.effect());
        if (potions == null || potions.isEmpty()) {
            return Optional.of("aucune potion vanilla ne donne l'effet " + e.effect());
        }
        if (e.amplifier() < 0 || e.durationTicks() <= 0) {
            return Optional.of("invalid amplifier or duration");
        }
        int maxAmp = potions.stream().mapToInt(p -> p[0]).max().orElse(0);
        if (e.amplifier() > maxAmp) {
            return Optional.of("amplificateur " + e.amplifier() + " > vanilla maximum " + maxAmp);
        }
        int maxDur = potions.stream().filter(p -> p[0] >= e.amplifier()).mapToInt(p -> p[1]).max().orElse(0);
        if (e.durationTicks() > maxDur) {
            return Optional.of("duration " + e.durationTicks() + " > maximum vanilla " + maxDur + " at amplifier " + e.amplifier());
        }
        if (e.durationTicks() > maxDurationTicks) {
            return Optional.of("duration " + e.durationTicks() + " > short duration " + maxDurationTicks);
        }
        return Optional.empty();
    }
}
