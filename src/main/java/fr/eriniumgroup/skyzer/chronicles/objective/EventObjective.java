package fr.eriniumgroup.skyzer.chronicles.objective;

import fr.eriniumgroup.skyzer.chronicles.model.LocalizedText;

import java.util.Optional;

/** Quelque chose d'arrivé dans un autre système du mod (contrat fini, Domaine posé…). */
public record EventObjective(Optional<String> id, Optional<LocalizedText> label, QuestEvent event, long count) implements Objective {
    @Override
    public ObjectiveType type() {
        return ObjectiveType.EVENT;
    }

    @Override
    public long required() {
        return count;
    }
}
