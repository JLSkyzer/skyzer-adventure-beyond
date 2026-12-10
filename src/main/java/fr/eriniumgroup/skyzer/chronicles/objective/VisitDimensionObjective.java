package fr.eriniumgroup.skyzer.chronicles.objective;

import fr.eriniumgroup.skyzer.chronicles.model.LocalizedText;
import net.minecraft.resources.ResourceLocation;

import java.util.Optional;

/** Visiter une dimension. */
public record VisitDimensionObjective(Optional<String> id, Optional<LocalizedText> label, ResourceLocation dimension)
        implements Objective {
    @Override
    public ObjectiveType type() {
        return ObjectiveType.VISIT_DIMENSION;
    }
}
