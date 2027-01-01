package fr.eriniumgroup.skyzer.web;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Un état trop gros pour un paquet part en morceaux, recollés chez le joueur avant d'être lus : rien n'est jamais coupé.
 * Les paquets d'une connexion arrivent dans l'ordre ; le dernier morceau voyage dans le paquet d'état lui-même.
 */
public final class WebParts {

    private final StringBuilder waiting = new StringBuilder();
    private boolean overflow;

    /** Morceaux d'au plus {@code max} caractères, au moins un ; un caractère codé sur deux n'est jamais séparé. */
    public static List<String> split(String json, int max) {
        List<String> out = new ArrayList<>();
        int from = 0;
        while (json.length() - from > max) {
            int to = from + max;
            if (Character.isHighSurrogate(json.charAt(to - 1))) {
                to--;
            }
            out.add(json.substring(from, to));
            from = to;
        }
        out.add(json.substring(from));
        return out;
    }

    /** Un morceau qui n'est pas le dernier ; {@code first} : ce qui traînait d'un envoi interrompu est oublié. */
    public void add(boolean first, String part) {
        if (first) {
            waiting.setLength(0);
            overflow = false;
        }
        overflow |= waiting.length() + part.length() > WebProtocol.MAX_JOINED_CHARS;
        if (!overflow) {
            waiting.append(part);
        }
    }

    /** Le texte entier, avec ce dernier morceau ; vide si l'envoi dépasse tout ce qui est permis. */
    public Optional<String> join(String last) {
        boolean lost = overflow;
        String whole = waiting.length() == 0 ? last : waiting.append(last).toString();
        waiting.setLength(0);
        waiting.trimToSize();
        overflow = false;
        return lost ? Optional.empty() : Optional.of(whole);
    }
}
