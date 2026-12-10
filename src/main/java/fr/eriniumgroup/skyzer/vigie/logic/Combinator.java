package fr.eriniumgroup.skyzer.vigie.logic;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;

import java.util.Locale;

/** Combinaison des conditions : toutes ({@code and}) ou au moins une ({@code or}). */
public enum Combinator {
    AND, OR;

    public static final Codec<Combinator> CODEC = Codec.STRING.comapFlatMap(s -> {
        for (Combinator c : values()) {
            if (c.key().equals(s)) {
                return DataResult.success(c);
            }
        }
        return DataResult.error(() -> "combinaison inconnue : " + s);
    }, Combinator::key);

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }
}
