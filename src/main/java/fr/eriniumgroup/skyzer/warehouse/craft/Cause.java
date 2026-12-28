package fr.eriniumgroup.skyzer.warehouse.craft;

import java.util.Locale;

/** Pourquoi une commande n'avance pas. Toujours une raison précise, jamais « erreur » (S8.5). */
public enum Cause {
    NONE,
    /** Il manque des ingrédients : la commande repart seule quand ils arrivent. */
    MISSING,
    /** Aucun poste ne sait faire cette carte. */
    NO_PLACE,
    /** Tous les postes qui savent la faire travaillent déjà. */
    BUSY,
    /** La grille ne donne plus ce résultat (recette retirée ou changée). */
    NO_RECIPE,
    /** La machine refuse un ingrédient : pleine, ou face fermée. */
    REFUSED,
    /** La machine a tout reçu mais rien ne sort : éteinte, sans courant, ou carte fausse. */
    NO_OUTPUT,
    /** Plus de place où poser ce qui est fait. */
    OUTPUT_FULL,
    /** Le Coupleur n'est plus collé à une machine. */
    NO_MACHINE,
    /** L'autre bout de la chaîne manque : aucun Coupleur de la même couleur. */
    NO_PAIR,
    /** Le brûleur ne chauffe pas encore assez. */
    COLD,
    PAUSED;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** Une panne à signaler au joueur, et non une simple attente. */
    public boolean alarming() {
        return this == NO_PLACE || this == NO_RECIPE || this == REFUSED || this == NO_OUTPUT || this == OUTPUT_FULL || this == NO_MACHINE;
    }
}
