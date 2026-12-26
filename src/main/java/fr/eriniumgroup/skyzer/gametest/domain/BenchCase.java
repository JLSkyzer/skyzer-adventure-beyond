package fr.eriniumgroup.skyzer.gametest.domain;

import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Un cas du banc.
 *
 * @param setup    met en place la cible
 * @param act      ce que tente l'acteur, une fois les chunks actifs
 * @param ticks    ticks laissés à l'action
 * @param happened vrai si la cible a changé
 * @param witness  faux quand personne n'a le droit (un creeper n'a pas de propriétaire)
 */
record BenchCase(String id, Consumer<BenchSite> setup, Consumer<BenchSite> act, int ticks, Predicate<BenchSite> happened, boolean witness) {

    static BenchCase now(String id, Consumer<BenchSite> setup, Consumer<BenchSite> act, Predicate<BenchSite> happened) {
        return new BenchCase(id, setup, act, 1, happened, true);
    }

    static BenchCase later(String id, int ticks, Consumer<BenchSite> setup, Consumer<BenchSite> act, Predicate<BenchSite> happened) {
        return new BenchCase(id, setup, act, ticks, happened, true);
    }

    BenchCase nobody() {
        return new BenchCase(id, setup, act, ticks, happened, false);
    }
}
