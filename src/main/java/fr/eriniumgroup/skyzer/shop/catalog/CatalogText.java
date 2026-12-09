package fr.eriniumgroup.skyzer.shop.catalog;

import com.mojang.serialization.Codec;

import java.util.Locale;
import java.util.Map;

/**
 * Texte du catalogue par langue ({@code {"fr_fr": "...", "en_us": "..."}}), contenu écrit par Killian.
 * Distinct de {@code chronicles.model.LocalizedText} (M7), qui porte en plus une clé de traduction.
 */
public record CatalogText(Map<String, String> byLocale) {

    public static final CatalogText EMPTY = new CatalogText(Map.of());

    public static final Codec<CatalogText> CODEC = Codec.unboundedMap(Codec.STRING, Codec.STRING)
            .xmap(m -> new CatalogText(Map.copyOf(m)), CatalogText::byLocale);

    public CatalogText {
        byLocale = Map.copyOf(byLocale);
    }

    public static CatalogText of(String fr, String en) {
        return new CatalogText(Map.of("fr_fr", fr, "en_us", en));
    }

    /** Langue exacte, sinon {@code en_us}, sinon chaîne vide. */
    public String resolve(String locale) {
        String key = locale == null ? "" : locale.toLowerCase(Locale.ROOT);
        String s = byLocale.get(key);
        if (s == null || s.isEmpty()) {
            s = byLocale.get("en_us");
        }
        return s == null ? "" : s;
    }

    public boolean isEmpty() {
        return byLocale.values().stream().allMatch(String::isEmpty);
    }
}
