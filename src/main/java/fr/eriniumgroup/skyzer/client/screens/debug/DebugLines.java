package fr.eriniumgroup.skyzer.client.screens.debug;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/** Range les lignes du F3 vanilla (1.20.1) et des autres mods dans des cartes. Pur. */
public final class DebugLines {

    public enum Card { POSITION, WORLD, PERFORMANCE, TARGET, MODS }

    public record Classified(Map<Card, List<String>> cards) {}

    private static final Pattern FORMATTING = Pattern.compile("§.");
    private static final List<String> POSITION = List.of("XYZ:", "Block:", "Chunk:", "Facing:", "Section-relative:");
    private static final List<String> WORLD = List.of("Biome:", "Client Light:", "Server Light:", "CH ", "SH ",
            "SC:", "Local Difficulty:", "Day ", "Sounds:", "Ambient:", "NoiseRouter ", "Terrain ", "Biome builder",
            "Mood");
    private static final List<String> PERFORMANCE = List.of("Minecraft ", "Integrated server @", "Java:", "Mem:",
            "Allocated:", "Allocation rate:", "CPU:", "Display:", "C: ", "E: ", "P: ", "Chunks[", "Debug:", "Debug charts",
            "For help:", "Off-Heap:");
    /** Cachées avec {@code reducedDebugInfo}, même si un autre mod les ajoute. */
    private static final List<String> REVEALING = List.of("XYZ:", "Block:", "Chunk:", "Section-relative:",
            "Targeted Block:", "Targeted Fluid:");

    private DebugLines() {}

    public static Classified classify(List<String> left, List<String> right, boolean reduced) {
        Map<Card, List<String>> cards = new EnumMap<>(Card.class);
        classify(left, reduced, cards);
        classify(right, reduced, cards);
        return new Classified(cards);
    }

    private static void classify(List<String> lines, boolean reduced, Map<Card, List<String>> cards) {
        // une section (cible, matériel) se poursuit jusqu'à la ligne vide
        Card section = null;
        boolean hidden = false;
        for (String line : lines) {
            String plain = line == null ? "" : FORMATTING.matcher(line).replaceAll("");
            if (plain.isBlank()) {
                section = null;
                hidden = false;
                continue;
            }
            if (plain.startsWith("Targeted ")) {
                section = Card.TARGET;
                hidden = reduced && startsWithAny(plain, REVEALING);
            }
            if (hidden || (reduced && startsWithAny(plain, REVEALING))) {
                continue;
            }
            Card card = section != null ? section : of(plain);
            if (plain.startsWith("Display:")) {
                section = Card.PERFORMANCE;
            }
            cards.computeIfAbsent(card, k -> new ArrayList<>()).add(line);
        }
    }

    private static Card of(String plain) {
        if (startsWithAny(plain, POSITION)) {
            return Card.POSITION;
        }
        if (startsWithAny(plain, WORLD) || plain.contains(" FC: ")) {
            return Card.WORLD;
        }
        if (startsWithAny(plain, PERFORMANCE) || plain.contains(" fps T:")) {
            return Card.PERFORMANCE;
        }
        return Card.MODS;
    }

    private static boolean startsWithAny(String line, List<String> prefixes) {
        for (String p : prefixes) {
            if (line.startsWith(p)) {
                return true;
            }
        }
        return false;
    }
}
