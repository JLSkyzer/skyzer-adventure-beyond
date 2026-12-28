package fr.eriniumgroup.skyzer.crew;

import javax.annotation.Nullable;
import java.text.Normalizer;
import java.util.Collection;
import java.util.Locale;
import java.util.regex.Pattern;

/** Règles des noms et sigles (E3.1). Lettres latines seulement : un sosie en cyrillique ne passe pas. */
public final class CrewNames {

    public static final int NAME_MIN = 3;
    public static final int NAME_MAX = 24;
    public static final int TAG_MIN = 2;
    public static final int TAG_MAX = 5;
    public static final int RANK_MAX = 16;

    private static final Pattern NAME = Pattern.compile("[\\p{IsLatin}0-9]+(?:[ '\\-][\\p{IsLatin}0-9]+)*");
    private static final Pattern TAG = Pattern.compile("[\\p{IsLatin}0-9]+");
    private static final Pattern MARKS = Pattern.compile("\\p{M}+");

    private CrewNames() {}

    /** Espaces de bord retirés, espaces multiples réduits, accents composés. */
    public static String clean(@Nullable String raw) {
        return raw == null ? "" : Normalizer.normalize(raw, Normalizer.Form.NFC).strip().replaceAll(" {2,}", " ");
    }

    /** Clé d'unicité : ni casse, ni accents, ni séparateurs. */
    public static String key(String raw) {
        String s = Normalizer.normalize(raw, Normalizer.Form.NFKD);
        s = MARKS.matcher(s).replaceAll("").toLowerCase(Locale.ROOT)
                .replace("œ", "oe").replace("æ", "ae").replace("ø", "o").replace("ł", "l").replace("ß", "ss").replace("ı", "i");
        return s.replaceAll("[ '\\-]", "");
    }

    /** Clé d'erreur, ou {@code null} si le nom convient. */
    @Nullable
    public static String checkName(String name, Collection<? extends String> forbidden) {
        if (name.length() < NAME_MIN || name.length() > NAME_MAX) {
            return "name_length";
        }
        if (!NAME.matcher(name).matches()) {
            return "name_chars";
        }
        return forbidden(name, forbidden) ? "name_forbidden" : null;
    }

    @Nullable
    public static String checkTag(String tag, Collection<? extends String> forbidden) {
        if (tag.length() < TAG_MIN || tag.length() > TAG_MAX) {
            return "tag_length";
        }
        if (!TAG.matcher(tag).matches()) {
            return "tag_chars";
        }
        return forbidden(tag, forbidden) ? "tag_forbidden" : null;
    }

    /** Ce texte contient-il un mot interdit ? */
    public static boolean forbidden(String text, Collection<? extends String> words) {
        String k = key(text);
        return words.stream().map(CrewNames::key).anyMatch(w -> !w.isEmpty() && k.contains(w));
    }
}
