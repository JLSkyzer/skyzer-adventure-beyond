package fr.eriniumgroup.skyzer.chronicles.objective;

import fr.eriniumgroup.skyzer.chronicles.model.LocalizedText;
import net.minecraft.resources.ResourceLocation;

import java.util.Optional;

/** Se trouver à moins de {@code radius} blocs d'un point d'une dimension. */
public record ZoneObjective(Optional<String> id, Optional<LocalizedText> label, ResourceLocation dimension, int x, int y, int z,
                            int radius) implements Objective {
    @Override
    public ObjectiveType type() {
        return ObjectiveType.ZONE;
    }
}
