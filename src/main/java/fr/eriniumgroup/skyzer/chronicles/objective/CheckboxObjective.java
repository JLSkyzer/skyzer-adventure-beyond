package fr.eriniumgroup.skyzer.chronicles.objective;

import fr.eriniumgroup.skyzer.chronicles.model.LocalizedText;

import java.util.Optional;

/** Case cochée par le joueur dans le livre. */
public record CheckboxObjective(Optional<String> id, Optional<LocalizedText> label) implements Objective {
    @Override
    public ObjectiveType type() {
        return ObjectiveType.CHECKBOX;
    }
}
