package fr.eriniumgroup.skyzer.spawn.tavern;

import java.util.ArrayList;
import java.util.List;

/** Registre des sources de rumeurs (contrat §3.16). */
public final class RumorSources {

    private static final List<RumorSource> SOURCES = new ArrayList<>();

    private RumorSources() {}

    public static synchronized void register(RumorSource s) {
        if (SOURCES.stream().anyMatch(x -> x.id().equals(s.id()))) {
            throw new IllegalStateException("source de rumeurs déjà enregistrée : " + s.id());
        }
        SOURCES.add(s);
    }

    public static synchronized void unregister(String id) {
        SOURCES.removeIf(s -> s.id().equals(id));
    }

    public static synchronized List<RumorSource> all() {
        return List.copyOf(SOURCES);
    }
}
