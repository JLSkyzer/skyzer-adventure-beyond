package fr.eriniumgroup.skyzer.contracts.gen;

import fr.eriniumgroup.skyzer.contracts.model.Difficulty;
import fr.eriniumgroup.skyzer.contracts.model.TargetKind;

/** Une cible tirable ; pour un objet, {@code depth} est la profondeur effective (rareté comprise). */
public record PoolTarget(TargetKind kind, String id, int act, Difficulty difficulty, int depth, boolean boss,
                         String namespace) {}
