package fr.eriniumgroup.skyzer.warehouse.journal;

import java.util.UUID;

/**
 * Un mouvement entre un robot et un bloc.
 *
 * @param store identifiant du bloc
 * @param delta positif : entre dans le bloc ; négatif : en sort
 */
public record Op<K>(OpId id, UUID store, K key, long delta) {}
