package fr.eriniumgroup.skyzer.web;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/**
 * Registre des écrans web et des préfixes de clés de traduction que leur page reçoit. Chaque plan déclare ses
 * écrans dans son {@code XxxSetup} avec des arguments littéraux (lus par un test des sources).
 */
public final class WebScreens {

    public static final String WEBTEST = "webtest";
    public static final String WEBTEST_HYBRID = "webtest_hybrid";
    /** Démonstration du message natif quand MCEF manque : aucune page. */
    public static final String WEBTEST_UNAVAILABLE = "webtest_unavailable";
    public static final String SETTINGS = "settings";

    private static final Pattern PREFIX = Pattern.compile("skyzer_beyond\\.[a-z0-9_]+(\\.[a-z0-9_]+)*\\.");
    private static final Map<String, Set<String>> DECLARED = new ConcurrentHashMap<>();

    private WebScreens() {}

    /** Déclare un écran et les préfixes de clés que sa page reçoit ; idempotent, les préfixes s'additionnent. */
    public static void declare(String id, String... i18nPrefixes) {
        if (!WebProtocol.validScreen(id)) {
            throw new IllegalArgumentException("nom d'écran invalide : " + id);
        }
        for (String p : i18nPrefixes) {
            if (p == null || !PREFIX.matcher(p).matches()) {
                throw new IllegalArgumentException("préfixe de traduction invalide : " + p);
            }
        }
        Set<String> set = DECLARED.computeIfAbsent(id, k -> java.util.Collections.synchronizedSet(new LinkedHashSet<>()));
        for (String p : i18nPrefixes) {
            set.add(p);
        }
    }

    public static boolean isDeclared(String id) {
        return DECLARED.containsKey(id);
    }

    public static List<String> i18nPrefixes(String id) {
        Set<String> set = DECLARED.get(id);
        List<String> declared = set == null ? List.of() : List.copyOf(set);
        return prefixesFor(id, declared);
    }

    /** Fonction pure : le kit, l'écran lui-même, puis les préfixes déclarés, sans doublon, dans cet ordre. */
    public static List<String> prefixesFor(String id, List<String> declared) {
        Set<String> out = new LinkedHashSet<>();
        out.add("skyzer_beyond.web.kit.");
        out.add("skyzer_beyond.web." + id + ".");
        out.addAll(declared);
        return new ArrayList<>(out);
    }
}
