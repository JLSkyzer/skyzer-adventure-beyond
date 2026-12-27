package fr.eriniumgroup.skyzer.vigie;

import fr.eriniumgroup.skyzer.vigie.logic.WatchedItem;

import java.util.List;

/** Lecture d'un stock. Appelée sur le seul fil du serveur. */
public interface StockSource {

    /** La Vigie touche un Entrepôt qui a au moins un rack. */
    boolean online();

    long count(WatchedItem w);

    List<StockEntry> contents(String filter, int page, int pageSize);

    /** Entrepôt pas encore relevé (chargement, câblage modifié) : la Vigie garde sa sortie en attendant. */
    default boolean booting() {
        return false;
    }

    /**
     * Décalage des lectures dans l'intervalle, ou -1 pour laisser la Vigie choisir. Les Vigies d'un même Entrepôt
     * donnent le même : elles lisent au même tick et ses totaux ne sont refaits qu'une fois.
     */
    default int phase() {
        return -1;
    }
}
