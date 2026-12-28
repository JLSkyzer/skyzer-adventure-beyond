package fr.eriniumgroup.skyzer.space.city.quarter.riddle;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Lecture de {@code city/riddles.json}. Les entrées invalides sont écartées et signalées. */
public final class RiddleBook {

    public static final int MAX_RIDDLES = 200;

    private RiddleBook() {}

    public static List<Riddle> parse(String json, List<String> errors) {
        List<Riddle> out = new ArrayList<>();
        try {
            for (JsonElement e : JsonParser.parseString(json).getAsJsonObject().getAsJsonArray("riddles")) {
                if (out.size() >= MAX_RIDDLES) {
                    break;
                }
                try {
                    out.add(one(e.getAsJsonObject()));
                } catch (RuntimeException ex) {
                    errors.add("riddle ignored: " + ex.getMessage());
                }
            }
        } catch (RuntimeException ex) {
            errors.add("unreadable riddles.json: " + ex.getMessage());
        }
        return out;
    }

    /** Le tirage de l'Observatoire (clé {@code sky}) ; vide : il pose les suites fixes du fichier. */
    public static Optional<Sky> sky(String json, List<String> errors) {
        try {
            JsonObject root = JsonParser.parseString(json).getAsJsonObject();
            if (!root.has("sky")) {
                return Optional.empty();
            }
            JsonObject o = root.getAsJsonObject("sky");
            List<Sky.Star> stars = new ArrayList<>();
            o.getAsJsonArray("stars").forEach(s -> stars.add(new Sky.Star(texts(s.getAsJsonObject().getAsJsonObject("name")),
                    texts(s.getAsJsonObject().getAsJsonObject("clue")))));
            return Optional.of(new Sky(texts(o.getAsJsonObject("question")), o.get("length").getAsInt(), o.get("choices").getAsInt(),
                    List.copyOf(stars)));
        } catch (RuntimeException ex) {
            errors.add("unreadable sky: " + ex.getMessage());
            return Optional.empty();
        }
    }

    private static Riddle one(JsonObject o) {
        List<String> answers = new ArrayList<>();
        if (o.has("answers")) {
            o.getAsJsonArray("answers").forEach(a -> answers.add(a.getAsString()));
        }
        List<Map<String, String>> choices = new ArrayList<>();
        if (o.has("choices")) {
            o.getAsJsonArray("choices").forEach(c -> choices.add(texts(c.getAsJsonObject())));
        }
        List<Integer> sequence = new ArrayList<>();
        if (o.has("sequence")) {
            JsonArray s = o.getAsJsonArray("sequence");
            s.forEach(i -> sequence.add(i.getAsInt()));
        }
        String id = o.get("id").getAsString();
        if (sequence.isEmpty() == answers.isEmpty()) {
            throw new IllegalArgumentException(id + ": 'answers' or 'sequence' is required");
        }
        if (!sequence.isEmpty() && (sequence.size() > Riddle.MAX_SEQUENCE || choices.size() > 12
                || sequence.stream().anyMatch(i -> i < 0 || i >= choices.size()))) {
            throw new IllegalArgumentException(id + ": sequence or choices out of range");
        }
        Map<String, String> question = texts(o.getAsJsonObject("question"));
        if (question.isEmpty()) {
            throw new IllegalArgumentException(id + ": empty question");
        }
        return new Riddle(id, o.get("quarter").getAsString(), question, List.copyOf(answers), List.copyOf(choices),
                List.copyOf(sequence));
    }

    private static Map<String, String> texts(JsonObject o) {
        Map<String, String> out = new LinkedHashMap<>();
        o.entrySet().forEach(e -> {
            String v = e.getValue().getAsString();
            out.put(e.getKey(), v.length() > 400 ? v.substring(0, 400) : v);
        });
        return out;
    }
}
