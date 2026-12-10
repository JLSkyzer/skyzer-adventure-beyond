package fr.eriniumgroup.skyzer.chronicles.objective;

import fr.eriniumgroup.skyzer.chronicles.model.LocalizedText;

import java.util.Optional;

/** Atteindre un niveau d'expérience. */
public record XpLevelObjective(Optional<String> id, Optional<LocalizedText> label, int level) implements Objective {
    @Override
    public ObjectiveType type() {
        return ObjectiveType.XP_LEVEL;
    }

    @Override
    public long required() {
        return level;
    }
}
