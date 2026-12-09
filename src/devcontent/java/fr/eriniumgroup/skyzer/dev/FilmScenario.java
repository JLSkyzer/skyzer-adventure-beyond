package fr.eriniumgroup.skyzer.dev;

import java.util.List;

/** Un scénario de film : les étapes qui prouvent un jalon, jouées par de vraies actions de joueur. */
public interface FilmScenario {
    /** Identifiant du jalon, valeur de {@code -Pfilm=<id>}. */
    String id();

    List<FilmStep> steps();

    /** Vrai : les étapes commencent dès la connexion (écran Sceau), sans attendre l'entrée dans le monde. */
    default boolean login() {
        return false;
    }
}
