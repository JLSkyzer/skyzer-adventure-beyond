package fr.eriniumgroup.skyzer.chronicles.objective;

import fr.eriniumgroup.skyzer.chronicles.model.LocalizedText;
import net.minecraft.resources.ResourceLocation;

import java.util.Optional;

/** Fabriquer (et, par défaut, cuire) un objet ou un tag. */
public record CraftObjective(Optional<String> id, Optional<LocalizedText> label, Optional<ResourceLocation> item,
                             Optional<ResourceLocation> tag, long count, boolean includeSmelting) implements Objective {
    @Override
    public ObjectiveType type() {
        return ObjectiveType.CRAFT;
    }

    @Override
    public long required() {
        return count;
    }
}
