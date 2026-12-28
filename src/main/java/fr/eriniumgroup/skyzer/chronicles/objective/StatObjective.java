package fr.eriniumgroup.skyzer.chronicles.objective;

import fr.eriniumgroup.skyzer.chronicles.model.LocalizedText;
import net.minecraft.resources.ResourceLocation;

import java.util.Optional;

/** Atteindre une valeur d'une statistique du jeu (sauts, distance parcourue…), comptée depuis toujours. */
public record StatObjective(Optional<String> id, Optional<LocalizedText> label, ResourceLocation stat, long value) implements Objective {
    @Override
    public ObjectiveType type() {
        return ObjectiveType.STAT;
    }

    @Override
    public long required() {
        return value;
    }
}
