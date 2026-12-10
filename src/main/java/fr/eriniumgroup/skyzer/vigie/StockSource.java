package fr.eriniumgroup.skyzer.vigie;

import fr.eriniumgroup.skyzer.vigie.logic.WatchedItem;

import java.util.List;

/** Lecture du stock d'un réseau, sans type AE2. Appelée sur le seul fil du serveur. */
public interface StockSource {

    /** Source d'une Vigie sans réseau. */
    StockSource OFFLINE = new StockSource() {
        @Override
        public boolean online() {
            return false;
        }

        @Override
        public long count(WatchedItem w) {
            return 0;
        }

        @Override
        public List<StockEntry> contents(String filter, int page, int pageSize) {
            return List.of();
        }
    };

    /** Réseau alimenté et canal attribué. */
    boolean online();

    long count(WatchedItem w);

    List<StockEntry> contents(String filter, int page, int pageSize);

    /** Réseau en cours de démarrage (chargement, câblage modifié) : la Vigie garde sa sortie en attendant. */
    default boolean booting() {
        return false;
    }

    /** Réseau actif mais d'un autre joueur : non lu, la Vigie se tient hors ligne. */
    default boolean foreign() {
        return false;
    }

    /**
     * Décalage des lectures dans l'intervalle, ou -1 pour laisser la Vigie choisir. Les Vigies d'un même réseau
     * donnent le même : elles lisent au même tick et le réseau ne recalcule son inventaire qu'une fois.
     */
    default int phase() {
        return -1;
    }
}
