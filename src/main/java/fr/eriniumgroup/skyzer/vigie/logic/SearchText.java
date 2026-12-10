package fr.eriniumgroup.skyzer.vigie.logic;

import java.text.Normalizer;
import java.util.Locale;

/** Comparaison de recherche sans accents ni casse ({@code « Épée »} trouve {@code « epee »}). */
public final class SearchText {

    private SearchText() {}

    public static String normalize(String s) {
        return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT).strip();
    }
}
