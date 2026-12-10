package fr.eriniumgroup.skyzer.contracts.gen;

import fr.eriniumgroup.skyzer.contracts.model.Difficulty;
import fr.eriniumgroup.skyzer.contracts.model.TargetKind;

/**
 * Une cible tirable ; pour un objet, {@code depth} est la profondeur effective (rareté comprise) et
 * {@code harvestable} dit s'il a une source comptée par les Contrats de récolte (voir {@link HarvestSources}).
 */
public record PoolTarget(TargetKind kind, String id, int act, Difficulty difficulty, int depth, boolean boss,
                         String namespace, boolean harvestable) {

    public PoolTarget(TargetKind kind, String id, int act, Difficulty difficulty, int depth, boolean boss,
                      String namespace) {
        this(kind, id, act, difficulty, depth, boss, namespace, true);
    }
}
