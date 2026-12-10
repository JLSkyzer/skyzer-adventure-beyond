package fr.eriniumgroup.skyzer.chronicles.objective;

import fr.eriniumgroup.skyzer.chronicles.model.LocalizedText;
import net.minecraft.resources.ResourceLocation;

import java.util.Optional;

/** Tuer une entité ou les entités d'un tag. */
public record KillObjective(Optional<String> id, Optional<LocalizedText> label, Optional<ResourceLocation> entity,
                            Optional<ResourceLocation> entityTag, long count) implements Objective {
    @Override
    public ObjectiveType type() {
        return ObjectiveType.KILL;
    }

    @Override
    public long required() {
        return count;
    }
}
