package fr.eriniumgroup.skyzer.messenger.flight;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Suppléments inter-dimension : un forfait par défaut et des surcharges par paire <b>non ordonnée</b>
 * (lignes {@code dimA|dimB|secondes|centimes}).
 */
public final class InterDimRules {

    private final InterDimRule fallback;
    private final Map<String, InterDimRule> pairs;
    private final List<String> warnings;

    private InterDimRules(InterDimRule fallback, Map<String, InterDimRule> pairs, List<String> warnings) {
        this.fallback = fallback;
        this.pairs = pairs;
        this.warnings = warnings;
    }

    public static InterDimRules parse(List<String> lines, long defaultSeconds, long defaultCents) {
        Map<String, InterDimRule> pairs = new HashMap<>();
        List<String> warnings = new ArrayList<>();
        for (String line : lines) {
            String[] f = line.split("\\|", -1);
            if (f.length != 4) {
                warnings.add("interDimPairs : ligne ignorée (4 champs attendus) : " + line);
                continue;
            }
            try {
                long seconds = Long.parseLong(f[2].trim());
                long cents = Long.parseLong(f[3].trim());
                if (seconds < 0 || cents < 0 || f[0].isBlank() || f[1].isBlank()) {
                    warnings.add("interDimPairs : valeurs négatives ou dimension vide : " + line);
                    continue;
                }
                pairs.put(key(f[0].trim(), f[1].trim()), new InterDimRule(seconds * 20, cents));
            } catch (NumberFormatException e) {
                warnings.add("interDimPairs : nombre illisible : " + line);
            }
        }
        return new InterDimRules(new InterDimRule(defaultSeconds * 20, defaultCents), Map.copyOf(pairs), List.copyOf(warnings));
    }

    /** Règle d'un trajet ; même dimension : {@code (0, 0)}. */
    public InterDimRule resolve(String dimA, String dimB) {
        if (dimA.equals(dimB)) return new InterDimRule(0, 0);
        return pairs.getOrDefault(key(dimA, dimB), fallback);
    }

    public List<String> warnings() {
        return warnings;
    }

    private static String key(String a, String b) {
        return a.compareTo(b) <= 0 ? a + "|" + b : b + "|" + a;
    }
}
