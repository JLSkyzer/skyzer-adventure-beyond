package fr.eriniumgroup.skyzer.contracts.gen;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/** Rapport du générateur : compteurs, exclusions, avertissements (dont les profondeurs relevées par la rareté). */
public record PoolReport(Map<String, Integer> counts, List<Exclusion> exclusions, List<String> warnings) {

    /** Une exclusion par ligne {@code id raison détail}, triée ; puis les avertissements. */
    public List<String> lines() {
        List<String> out = new ArrayList<>();
        for (Exclusion e : exclusions) {
            out.add((e.id() + " " + e.reason() + " " + e.detail()).strip());
        }
        Collections.sort(out);
        out.addAll(warnings);
        return out;
    }
}
