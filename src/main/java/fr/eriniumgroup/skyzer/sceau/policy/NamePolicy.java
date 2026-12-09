package fr.eriniumgroup.skyzer.sceau.policy;

import java.util.Locale;
import java.util.regex.Pattern;

/** Pseudos : {@code [A-Za-z0-9_]{3,16}}, verrouillés sans tenir compte de la casse. */
public final class NamePolicy {

    private static final Pattern VALID = Pattern.compile("[A-Za-z0-9_]{3,16}");

    private NamePolicy() {}

    public static boolean valid(String name) {
        return name != null && VALID.matcher(name).matches();
    }

    public static String key(String name) {
        return name.toLowerCase(Locale.ROOT);
    }

    public static boolean caseConflict(String requested, String registered) {
        return key(requested).equals(key(registered)) && !requested.equals(registered);
    }
}
