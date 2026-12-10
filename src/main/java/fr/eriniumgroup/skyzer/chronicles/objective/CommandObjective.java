package fr.eriniumgroup.skyzer.chronicles.objective;

import fr.eriniumgroup.skyzer.chronicles.model.LocalizedText;

import java.util.Optional;

/** Validé par la commande {@code /skz chronicles complete} (KubeJS, CustomNPCs). */
public record CommandObjective(Optional<String> id, Optional<LocalizedText> label) implements Objective {
    @Override
    public ObjectiveType type() {
        return ObjectiveType.COMMAND;
    }
}
