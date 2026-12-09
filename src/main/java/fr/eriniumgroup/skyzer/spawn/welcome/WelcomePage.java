package fr.eriniumgroup.skyzer.spawn.welcome;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Contenu de l'écran d'accueil : sections de texte et liens https. Limites : 12 sections, 8 liens, 4 000 caractères par texte, 32 Kio. */
public record WelcomePage(String title, List<Section> sections, List<Link> links) {

    public record Section(String id, String title, String body) {}

    public record Link(String label, String url) {}

    public static final int MAX_SECTIONS = 12, MAX_LINKS = 8, MAX_TEXT = 4_000, MAX_BYTES = 32 * 1024;

    /** Lit et valide ; {@code empty} si le JSON est invalide ou hors limites (le contenu précédent est alors conservé). */
    public static Optional<WelcomePage> parse(String json) {
        if (json == null || json.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > MAX_BYTES) {
            return Optional.empty();
        }
        try {
            JsonObject o = JsonParser.parseString(json).getAsJsonObject();
            String title = text(o, "title");
            List<Section> sections = new ArrayList<>();
            for (JsonElement e : array(o, "sections")) {
                JsonObject s = e.getAsJsonObject();
                sections.add(new Section(text(s, "id"), text(s, "title"), text(s, "body")));
            }
            List<Link> links = new ArrayList<>();
            for (JsonElement e : array(o, "links")) {
                JsonObject l = e.getAsJsonObject();
                String url = text(l, "url");
                if (!url.startsWith("https://")) {
                    return Optional.empty();
                }
                links.add(new Link(text(l, "label"), url));
            }
            if (sections.size() > MAX_SECTIONS || links.size() > MAX_LINKS) {
                return Optional.empty();
            }
            return Optional.of(new WelcomePage(title, List.copyOf(sections), List.copyOf(links)));
        } catch (RuntimeException e) {
            return Optional.empty();
        }
    }

    private static JsonArray array(JsonObject o, String key) {
        return o.has(key) ? o.getAsJsonArray(key) : new JsonArray();
    }

    private static String text(JsonObject o, String key) {
        String v = o.has(key) ? o.get(key).getAsString() : "";
        if (v.length() > MAX_TEXT) {
            throw new IllegalArgumentException("texte trop long : " + key);
        }
        return v;
    }

    public String toJson() {
        JsonObject o = new JsonObject();
        o.addProperty("title", title);
        JsonArray s = new JsonArray();
        for (Section x : sections) {
            JsonObject j = new JsonObject();
            j.addProperty("id", x.id());
            j.addProperty("title", x.title());
            j.addProperty("body", x.body());
            s.add(j);
        }
        o.add("sections", s);
        JsonArray l = new JsonArray();
        for (Link x : links) {
            JsonObject j = new JsonObject();
            j.addProperty("label", x.label());
            j.addProperty("url", x.url());
            l.add(j);
        }
        o.add("links", l);
        return o.toString();
    }
}
