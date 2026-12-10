package fr.eriniumgroup.skyzer.chronicles.model;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import net.minecraft.network.chat.Component;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Texte bilingue d'une donnée (quêtes, chapitres…) : soit une clé de traduction, soit un texte par langue.
 * En JSON : {@code "ma.cle"}, {@code {"key":"ma.cle"}} ou {@code {"fr_fr":"…","en_us":"…"}}.
 */
public record LocalizedText(Optional<String> key, Map<String, String> byLocale) {

    private static final int MAX_CHARS = 4_000;

    public static final Codec<LocalizedText> CODEC = Codec.either(Codec.STRING, Codec.unboundedMap(Codec.STRING, Codec.STRING))
            .flatXmap(LocalizedText::fromEither, t -> DataResult.success(t.toEither()));

    public LocalizedText {
        byLocale = Collections.unmodifiableMap(new LinkedHashMap<>(byLocale));
    }

    public static LocalizedText literal(String fr, String en) {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("fr_fr", fr);
        m.put("en_us", en);
        return new LocalizedText(Optional.empty(), m);
    }

    private static DataResult<LocalizedText> fromEither(Either<String, Map<String, String>> e) {
        Optional<String> key = e.left();
        if (key.isPresent()) {
            return ofKey(key.get());
        }
        Map<String, String> map = e.right().orElseThrow();
        if (map.size() == 1 && map.containsKey("key")) {
            return ofKey(map.get("key"));
        }
        if (map.isEmpty() || map.containsKey("key")) {
            return DataResult.error(() -> "texte vide ou ambigu (clé et langues à la fois)");
        }
        if (map.values().stream().anyMatch(v -> v.length() > MAX_CHARS)) {
            return DataResult.error(() -> "texte trop long");
        }
        return DataResult.success(new LocalizedText(Optional.empty(), map));
    }

    private static DataResult<LocalizedText> ofKey(String k) {
        if (k.isBlank() || k.length() > 256) {
            return DataResult.error(() -> "clé de traduction invalide");
        }
        return DataResult.success(new LocalizedText(Optional.of(k), Map.of()));
    }

    private Either<String, Map<String, String>> toEither() {
        return key.<Either<String, Map<String, String>>>map(Either::left).orElseGet(() -> Either.right(byLocale));
    }

    /** Langue demandée, sinon {@code en_us}, sinon la première, sinon la clé. */
    public String resolve(String locale) {
        String v = byLocale.get(locale);
        if (v == null) {
            v = byLocale.get("en_us");
        }
        if (v == null) {
            v = byLocale.values().stream().findFirst().orElse(key.orElse(""));
        }
        return v;
    }

    /** Une clé reste traduite par le client ; un texte saisi perd le signe de section (codes de couleur). */
    public Component toComponent(String locale) {
        return key.<Component>map(Component::translatable)
                .orElseGet(() -> Component.literal(resolve(locale).replace("§", "")));
    }

    public JsonElement toJson() {
        if (key.isPresent()) {
            return new JsonPrimitive(key.get());
        }
        JsonObject o = new JsonObject();
        byLocale.forEach(o::addProperty);
        return o;
    }
}
