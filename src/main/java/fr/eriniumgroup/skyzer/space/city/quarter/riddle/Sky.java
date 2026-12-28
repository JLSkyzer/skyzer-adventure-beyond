package fr.eriniumgroup.skyzer.space.city.quarter.riddle;

import net.minecraft.util.RandomSource;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Le ciel de l'Observatoire : chaque passage y tire une nouvelle suite d'étoiles, dite par leurs indices. */
public record Sky(Map<String, String> question, int length, int choices, List<Star> stars) {

    /** Une étoile et l'indice qui la désigne, en français et en anglais. */
    public record Star(Map<String, String> name, Map<String, String> clue) {}

    public Sky {
        if (length < 2 || length > Riddle.MAX_SEQUENCE || choices < length || choices > 12 || stars.size() < choices) {
            throw new IllegalArgumentException("sky: length, choices or stars out of range");
        }
    }

    public Riddle draw(String quarter, RandomSource random) {
        List<Star> left = new ArrayList<>(stars), shown = new ArrayList<>();
        while (shown.size() < choices) {
            shown.add(left.remove(random.nextInt(left.size())));
        }
        List<Integer> free = new ArrayList<>(), sequence = new ArrayList<>();
        for (int i = 0; i < choices; i++) {
            free.add(i);
        }
        while (sequence.size() < length) {
            sequence.add(free.remove(random.nextInt(free.size())));
        }
        Map<String, String> said = new LinkedHashMap<>();
        question.forEach((lang, text) -> said.put(lang, text.replace("%s",
                String.join(", ", sequence.stream().map(i -> Riddle.text(shown.get(i).clue(), lang)).toList()))));
        return new Riddle("sky", quarter, said, List.of(), shown.stream().map(Star::name).toList(), List.copyOf(sequence));
    }
}
