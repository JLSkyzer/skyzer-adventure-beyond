package fr.eriniumgroup.skyzer.chronicles.objective;

import fr.eriniumgroup.skyzer.chronicles.model.LocalizedText;
import net.minecraft.resources.ResourceLocation;

import java.util.Optional;

/** Casser un bloc ou les blocs d'un tag. */
public record BreakObjective(Optional<String> id, Optional<LocalizedText> label, Optional<ResourceLocation> block,
                             Optional<ResourceLocation> blockTag, long count) implements Objective {
    @Override
    public ObjectiveType type() {
        return ObjectiveType.BREAK;
    }

    @Override
    public long required() {
        return count;
    }
}
