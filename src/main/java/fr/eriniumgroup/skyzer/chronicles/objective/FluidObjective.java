package fr.eriniumgroup.skyzer.chronicles.objective;

import fr.eriniumgroup.skyzer.chronicles.model.LocalizedText;
import net.minecraft.resources.ResourceLocation;

import java.util.Optional;

/** Porter une quantité de fluide (en mB) dans ses seaux et réservoirs. */
public record FluidObjective(Optional<String> id, Optional<LocalizedText> label, Optional<ResourceLocation> fluid, Optional<ResourceLocation> fluidTag,
                             long amount) implements Objective {
    @Override
    public ObjectiveType type() {
        return ObjectiveType.FLUID;
    }

    @Override
    public long required() {
        return amount;
    }
}
