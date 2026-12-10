package fr.eriniumgroup.skyzer.codex;

import fr.eriniumgroup.skyzer.chronicles.model.LocalizedText;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Ce qu'il faut pour nommer et dessiner un fragment des deux côtés : sur le serveur les collections chargées, sur un
 * client connecté à un serveur le résumé reçu à la connexion.
 */
public final class CodexIndex {

    public record Entry(LocalizedText title, CodexTheme theme, int total) {
    }

    private static volatile Map<String, Entry> received = Map.of();

    private CodexIndex() {}

    public static void receive(Map<String, Entry> entries) {
        received = Map.copyOf(entries);
    }

    public static Map<String, Entry> ofLoaded() {
        Map<String, Entry> out = new LinkedHashMap<>();
        CodexCollections.all().forEach((id, c) -> out.put(id, new Entry(c.title(), c.theme(), c.fragments().size())));
        return out;
    }

    public static Optional<Entry> get(String id) {
        Entry e = received.get(id);
        if (e != null) {
            return Optional.of(e);
        }
        return CodexCollections.get(id).map(c -> new Entry(c.title(), c.theme(), c.fragments().size()));
    }
}
