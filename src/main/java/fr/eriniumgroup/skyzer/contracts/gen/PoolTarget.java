package fr.eriniumgroup.skyzer.contracts.gen;

import fr.eriniumgroup.skyzer.contracts.model.Difficulty;
import fr.eriniumgroup.skyzer.contracts.model.HarvestWay;
import fr.eriniumgroup.skyzer.contracts.model.TargetKind;

import java.util.Set;

/**
 * Une cible tirable ; pour un objet, {@code depth} est la profondeur effective (origine et rareté comprises) et
 * {@code ways} ses sources comptées par les Contrats de récolte (voir {@link HarvestSources}). {@code weeklyOnly} :
 * trop rare pour un Contrat du jour.
 */
public record PoolTarget(TargetKind kind, String id, int act, Difficulty difficulty, int depth, boolean boss,
                         String namespace, Set<HarvestWay> ways, boolean weeklyOnly) {

    public PoolTarget(TargetKind kind, String id, int act, Difficulty difficulty, int depth, boolean boss,
                      String namespace) {
        this(kind, id, act, difficulty, depth, boss, namespace, Set.of(HarvestWay.MOB), false);
    }

    public boolean harvestable() {
        return !ways.isEmpty();
    }
}
