package fr.eriniumgroup.skyzer.chronicles.objective;

import fr.eriniumgroup.skyzer.chronicles.model.LocalizedText;
import net.minecraft.resources.ResourceLocation;

import java.util.Optional;

/** Visiter un biome ou les biomes d'un tag. */
public record VisitBiomeObjective(Optional<String> id, Optional<LocalizedText> label, Optional<ResourceLocation> biome,
                                  Optional<ResourceLocation> biomeTag) implements Objective {
    @Override
    public ObjectiveType type() {
        return ObjectiveType.VISIT_BIOME;
    }
}
