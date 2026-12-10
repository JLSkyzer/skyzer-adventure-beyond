package fr.eriniumgroup.skyzer.earlywindow.scene;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Chaînes de l'écran de chargement : copie générée des clés {@code skyzer_beyond.loading.*} du mod. */
public final class EarlyTexts {

    private static final String QUOTE = "skyzer_beyond.loading.quote.";

    private final Map<String, String> values;

    private EarlyTexts(Map<String, String> values) {
        this.values = values;
    }

    /** Langue de {@code options.txt}, {@code en_us} par défaut. */
    public static String language(Path gameDir) {
        try {
            for (String line : Files.readAllLines(gameDir.resolve("options.txt"), StandardCharsets.UTF_8)) {
                if (line.startsWith("lang:")) {
                    String lang = line.substring(5).trim().toLowerCase(java.util.Locale.ROOT);
                    // la valeur entre dans un nom de ressource : forme stricte
                    return lang.matches("[a-z]{2,3}_[a-z]{2,4}") ? lang : "en_us";
                }
            }
        } catch (IOException | RuntimeException e) {
            return "en_us";
        }
        return "en_us";
    }

    public static EarlyTexts load(ClassLoader cl, String lang) {
        Map<String, String> values = new HashMap<>();
        read(cl, "en_us", values);
        if (!"en_us".equals(lang)) {
            read(cl, lang, values);
        }
        return new EarlyTexts(values);
    }

    private static void read(ClassLoader cl, String lang, Map<String, String> into) {
        try (InputStream in = cl.getResourceAsStream(LayerSource.JAR_ROOT + "lang/" + lang + ".json")) {
            if (in == null) {
                return;
            }
            JsonObject o = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            o.entrySet().forEach(e -> into.put(e.getKey(), e.getValue().getAsString()));
        } catch (IOException | RuntimeException e) {
            // chaînes absentes : l'écran s'affiche sans texte
        }
    }

    public List<String> keys() {
        return values.keySet().stream().sorted().toList();
    }

    /** Citations triées par numéro. */
    public List<String> quotes() {
        TreeMap<Integer, String> sorted = new TreeMap<>();
        values.forEach((k, v) -> {
            if (k.startsWith(QUOTE)) {
                try {
                    sorted.put(Integer.parseInt(k.substring(QUOTE.length())), v);
                } catch (NumberFormatException ignored) {
                    // clé hors format : pas une citation
                }
            }
        });
        return new ArrayList<>(sorted.values());
    }

    public String get(String key) {
        return values.getOrDefault(key, "");
    }
}
