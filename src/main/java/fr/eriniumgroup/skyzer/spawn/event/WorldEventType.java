package fr.eriniumgroup.skyzer.spawn.event;

import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

/**
 * Événement du monde (contrat §3.16). Le registre ne planifie rien : chaque type planifie lui-même son démarrage dans son propre tick
 * et expose {@link #nextStartTick()} / {@link #running()}.
 */
public interface WorldEventType {

    /** Identifiant complet {@code skyzer_beyond:<id>}. */
    String id();

    ResourceKey<Level> dimension();

    /** Démarre l'événement dans {@code level} (le niveau de {@link #dimension()}). */
    void start(ServerLevel level);

    boolean running();

    /** Tick de jeu du prochain démarrage prévu (0 ou passé : rien de prévu). */
    long nextStartTick();
}
