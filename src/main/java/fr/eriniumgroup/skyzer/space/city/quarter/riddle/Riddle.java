package fr.eriniumgroup.skyzer.space.city.quarter.riddle;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Une énigme : question en français et en anglais, réponses acceptées (texte) ou suite d'étoiles (constellation).
 * La réponse ne quitte jamais le serveur.
 */
public record Riddle(String id, String quarter, Map<String, String> question, List<String> answers,
                     List<Map<String, String>> choices, List<Integer> sequence) {

    public static final int MAX_ANSWER = 64;
    public static final int MAX_SEQUENCE = 8;

    public boolean isSequence() {
        return !sequence.isEmpty();
    }

    /** Accents, casse et espaces ignorés ; l'apostrophe typographique vaut l'apostrophe droite. */
    public static String normalize(String s) {
        return Normalizer.normalize(s.replace('’', '\''), Normalizer.Form.NFD).replaceAll("\\p{M}+", "")
                .toLowerCase(Locale.ROOT).strip().replaceAll("\\s+", " ");
    }

    public boolean check(String answer) {
        if (answer == null || answer.length() > MAX_ANSWER || isSequence()) {
            return false;
        }
        String given = normalize(answer);
        return !given.isEmpty() && answers.stream().anyMatch(a -> normalize(a).equals(given));
    }

    public boolean check(List<Integer> seq) {
        return isSequence() && seq != null && seq.size() <= MAX_SEQUENCE && sequence.equals(seq);
    }

    /** Texte dans la langue demandée, sinon anglais, sinon la première. */
    public static String text(Map<String, String> byLocale, String locale) {
        String v = byLocale.get(locale);
        if (v != null) {
            return v;
        }
        return byLocale.getOrDefault("en_us", byLocale.values().stream().findFirst().orElse(""));
    }
}
