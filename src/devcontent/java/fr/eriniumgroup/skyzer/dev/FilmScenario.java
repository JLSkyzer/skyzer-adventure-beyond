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

    /** Vrai : la capture commence sur l'écran d'accueil et c'est le scénario qui se connecte. */
    default boolean titre() {
        return false;
    }

    /** Vrai : les toasts du jeu restent à l'écran (sinon l'automate les efface à chaque tick). */
    default boolean toasts() {
        return false;
    }

    /** Vrai : la souris du jeu reste au bord gauche, pour qu'aucune infobulle ne vienne sur l'image. */
    default boolean parkedMouse() {
        return false;
    }
}
