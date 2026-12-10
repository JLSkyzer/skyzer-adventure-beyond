package fr.eriniumgroup.skyzer.chronicles.objective;

import fr.eriniumgroup.skyzer.chronicles.model.LocalizedText;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;

import java.util.Optional;

/** Posséder ({@code consume = false}) ou livrer ({@code consume = true}) un objet ou un tag. */
public record ItemObjective(Optional<String> id, Optional<LocalizedText> label, Optional<ResourceLocation> item,
                            Optional<ResourceLocation> tag, Optional<CompoundTag> nbt, boolean strictNbt, long count,
                            boolean consume) implements Objective {
    @Override
    public ObjectiveType type() {
        return ObjectiveType.ITEM;
    }

    @Override
    public long required() {
        return count;
    }
}
