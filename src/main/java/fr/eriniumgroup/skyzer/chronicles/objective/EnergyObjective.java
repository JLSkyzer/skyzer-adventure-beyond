package fr.eriniumgroup.skyzer.chronicles.objective;

import fr.eriniumgroup.skyzer.chronicles.model.LocalizedText;

import java.util.Optional;

/** Porter une quantité d'énergie (en FE) dans ses batteries et outils. */
public record EnergyObjective(Optional<String> id, Optional<LocalizedText> label, long amount) implements Objective {
    @Override
    public ObjectiveType type() {
        return ObjectiveType.ENERGY;
    }

    @Override
    public long required() {
        return amount;
    }
}
