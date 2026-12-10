package fr.eriniumgroup.skyzer.chronicles.objective;

import fr.eriniumgroup.skyzer.chronicles.model.LocalizedText;
import net.minecraft.resources.ResourceLocation;

import java.util.Optional;

/** Obtenir un progrès (advancement). */
public record AdvancementObjective(Optional<String> id, Optional<LocalizedText> label, ResourceLocation advancement)
        implements Objective {
    @Override
    public ObjectiveType type() {
        return ObjectiveType.ADVANCEMENT;
    }
}
