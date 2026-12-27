package fr.eriniumgroup.skyzer.warehouse.rack;

import java.util.Map;
import java.util.function.ObjLongConsumer;

/** Contenu d'un bloc de rangement : rack, Casier ou Rack compacteur. Règle pure, quantités en {@code long}. */
public interface Shelf<K> {

    /** Quantité qu'on peut en sortir sous cette forme. */
    long count(K key);

    /** Range ce qui tient ; rend la quantité rangée. */
    long insert(K key, long n);

    /** Sort jusqu'à {@code n} objets ; rend la quantité sortie. */
    long extract(K key, long n);

    /** Reprise après une coupure : remet au-delà de la capacité plutôt que de perdre. Rend ce qui n'a aucune place. */
    long forceInsert(K key, long n);

    /** En contient déjà, ou lui est consacré : ce dépôt va d'abord là. */
    default boolean holds(K key) {
        return count(key) > 0;
    }

    /** Attend cet objet plutôt qu'un autre : case réservée, Casier. */
    default boolean wants(K key) {
        return false;
    }

    Shelf<K> copy();

    boolean isEmpty();

    /** Chaque forme que l'on peut en sortir, et combien. Dans un compacteur, les formes partagent le même compte. */
    void each(ObjLongConsumer<K> to);

    /** Ce qui reste libre sous cette forme une fois sorti tout ce qui est déjà promis. */
    default long free(K key, Map<K, Long> promised) {
        return count(key) - promised.getOrDefault(key, 0L);
    }
}
