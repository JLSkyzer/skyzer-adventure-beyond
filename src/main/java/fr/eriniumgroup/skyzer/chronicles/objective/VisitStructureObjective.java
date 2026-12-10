package fr.eriniumgroup.skyzer.chronicles.objective;

import fr.eriniumgroup.skyzer.chronicles.model.LocalizedText;
import net.minecraft.resources.ResourceLocation;

import java.util.Optional;

/** Visiter une structure ou les structures d'un tag (être dans une de ses pièces). */
public record VisitStructureObjective(Optional<String> id, Optional<LocalizedText> label, Optional<ResourceLocation> structure,
                                      Optional<ResourceLocation> structureTag) implements Objective {
    @Override
    public ObjectiveType type() {
        return ObjectiveType.VISIT_STRUCTURE;
    }
}
