package fr.eriniumgroup.skyzer.earlywindow.scene;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.Reader;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Description de la scène (calques, barre, citations). Remplaçable par l'utilisateur : tout champ est vérifié et
 * l'erreur nomme le champ fautif. Les champs d'animation sans objet valent 0 ou {@code null}.
 */
public record SceneManifest(int version, int[] size, List<Layer> layers, Bar bar, Quotes quotes) {

    public record Layer(String id, String file, int z, Anim anim) {}

    public record Anim(String type, double period, double phase, double min, double max, double amplitude,
                       double[] from, double[] to, double duration) {}

    /** Position et taille de la barre en fractions d'écran. */
    public record Bar(double y, double width, double height) {}

    public record Quotes(double y, long intervalMillis) {}

    private static final Set<String> TYPES = Set.of("none", "twinkle", "pulse", "rotate", "drift", "shooting_star");
    /** Nom simple : jamais de chemin dans un manifeste remplaçable. */
    private static final Pattern FILE = Pattern.compile("[a-z0-9_-]+\\.png");
    private static final int MAX_LAYERS = 64;

    public static SceneManifest parse(Reader in) {
        JsonObject root;
        try {
            root = JsonParser.parseReader(in).getAsJsonObject();
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("JSON illisible : " + e.getMessage());
        }
        int version = (int) number(root, "version", "version");
        if (version != 1) {
            throw new IllegalArgumentException("version inconnue : " + version);
        }
        double[] size = pair(root, "size", "size");
        if (size[0] < 1 || size[1] < 1 || size[0] > 8192 || size[1] > 8192) {
            throw new IllegalArgumentException("size hors bornes");
        }
        JsonArray array = array(root, "layers", "layers");
        if (array.isEmpty() || array.size() > MAX_LAYERS) {
            throw new IllegalArgumentException("layers : de 1 à " + MAX_LAYERS + " calques");
        }
        List<Layer> layers = new ArrayList<>();
        for (int i = 0; i < array.size(); i++) {
            String at = "layers[" + i + "]";
            JsonObject l = object(array.get(i), at);
            String file = string(l, "file", at + ".file");
            if (!FILE.matcher(file).matches()) {
                throw new IllegalArgumentException(at + ".file : nom de fichier refusé");
            }
            layers.add(new Layer(string(l, "id", at + ".id"), file, (int) number(l, "z", at + ".z"),
                    anim(object(l.get("anim"), at + ".anim"), at + ".anim")));
        }
        layers.sort(java.util.Comparator.comparingInt(Layer::z));
        JsonObject b = object(root.get("bar"), "bar");
        JsonObject q = object(root.get("quotes"), "quotes");
        long interval = (long) number(q, "intervalMillis", "quotes.intervalMillis");
        if (interval < 1000) {
            throw new IllegalArgumentException("quotes.intervalMillis : au moins 1000");
        }
        return new SceneManifest(version, new int[] {(int) size[0], (int) size[1]}, List.copyOf(layers),
                new Bar(fraction(b, "y", "bar.y"), fraction(b, "width", "bar.width"), fraction(b, "height", "bar.height")),
                new Quotes(fraction(q, "y", "quotes.y"), interval));
    }

    private static Anim anim(JsonObject a, String at) {
        String type = string(a, "type", at + ".type");
        if (!TYPES.contains(type)) {
            throw new IllegalArgumentException(at + ".type inconnu : " + type + " (anim.type)");
        }
        double period = 0;
        double phase = a.has("phase") ? number(a, "phase", at + ".phase") : 0;
        double min = 0;
        double max = 0;
        double amplitude = 0;
        double[] from = null;
        double[] to = null;
        double duration = 0;
        if (!type.equals("none")) {
            period = positive(a, "period", at + ".period");
        }
        switch (type) {
            case "twinkle", "pulse" -> {
                min = fraction(a, "min", at + ".min");
                max = fraction(a, "max", at + ".max");
            }
            case "rotate" -> from = pair(a, "from", at + ".from");
            case "drift" -> {
                amplitude = number(a, "amplitude", at + ".amplitude");
                if (Math.abs(amplitude) > 256) {
                    throw new IllegalArgumentException(at + ".amplitude hors bornes");
                }
            }
            case "shooting_star" -> {
                from = pair(a, "from", at + ".from");
                to = pair(a, "to", at + ".to");
                duration = positive(a, "duration", at + ".duration");
            }
            default -> {
            }
        }
        return new Anim(type, period, phase, min, max, amplitude, from, to, duration);
    }

    private static JsonObject object(JsonElement e, String at) {
        if (e == null || !e.isJsonObject()) {
            throw new IllegalArgumentException("champ manquant ou non objet : " + at);
        }
        return e.getAsJsonObject();
    }

    private static JsonArray array(JsonObject o, String key, String at) {
        JsonElement e = o.get(key);
        if (e == null || !e.isJsonArray()) {
            throw new IllegalArgumentException("champ manquant ou non liste : " + at);
        }
        return e.getAsJsonArray();
    }

    private static String string(JsonObject o, String key, String at) {
        JsonElement e = o.get(key);
        if (e == null || !e.isJsonPrimitive() || !e.getAsJsonPrimitive().isString() || e.getAsString().isEmpty()) {
            throw new IllegalArgumentException("champ manquant ou non texte : " + at);
        }
        return e.getAsString();
    }

    private static double number(JsonObject o, String key, String at) {
        JsonElement e = o.get(key);
        if (e == null || !e.isJsonPrimitive() || !e.getAsJsonPrimitive().isNumber()
                || !Double.isFinite(e.getAsDouble())) {
            throw new IllegalArgumentException("champ manquant ou non numérique : " + at);
        }
        return e.getAsDouble();
    }

    private static double positive(JsonObject o, String key, String at) {
        double v = number(o, key, at);
        if (v <= 0) {
            throw new IllegalArgumentException(at + " doit être positif");
        }
        return v;
    }

    private static double fraction(JsonObject o, String key, String at) {
        double v = number(o, key, at);
        if (v < 0 || v > 1) {
            throw new IllegalArgumentException(at + " hors de [0, 1]");
        }
        return v;
    }

    private static double[] pair(JsonObject o, String key, String at) {
        JsonArray a = array(o, key, at);
        if (a.size() != 2 || !a.get(0).isJsonPrimitive() || !a.get(1).isJsonPrimitive()) {
            throw new IllegalArgumentException("deux nombres attendus : " + at);
        }
        try {
            return new double[] {a.get(0).getAsDouble(), a.get(1).getAsDouble()};
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("deux nombres attendus : " + at);
        }
    }
}
