package fr.eriniumgroup.skyzer.chronicles.objective;

import fr.eriniumgroup.skyzer.chronicles.model.LocalizedText;

import java.util.Optional;

/** Un objectif de quête. Les identifiants de registre sont résolus à l'usage, jamais à la lecture. */
public sealed interface Objective permits ItemObjective, CraftObjective, KillObjective, VisitBiomeObjective,
        VisitDimensionObjective, VisitStructureObjective, PlaceObjective, BreakObjective, AdvancementObjective,
        XpLevelObjective, CheckboxObjective, CommandObjective, EventObjective, FluidObjective, EnergyObjective, ZoneObjective,
        StatObjective {

    ObjectiveType type();

    /** Identifiant local facultatif (cible de {@code /skz chronicles complete}). */
    Optional<String> id();

    /** Libellé saisi par le staff ; absent : libellé généré. */
    Optional<LocalizedText> label();

    /** Cible du compteur (au moins 1). */
    default long required() {
        return 1;
    }
}
