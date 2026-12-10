package fr.eriniumgroup.skyzer.vigie.logic;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;

import java.util.Locale;

/** Opérateur d'une condition de la Vigie ; en JSON, son nom en minuscules ({@code "ge"}). */
public enum Comparison {
    LT("<"), LE("≤"), EQ("="), GE("≥"), GT(">");

    public static final Codec<Comparison> CODEC = Codec.STRING.comapFlatMap(s -> {
        for (Comparison c : values()) {
            if (c.key().equals(s)) {
                return DataResult.success(c);
            }
        }
        return DataResult.error(() -> "opérateur inconnu : " + s);
    }, Comparison::key);

    private final String symbol;

    Comparison(String symbol) {
        this.symbol = symbol;
    }

    public String symbol() {
        return symbol;
    }

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    public boolean test(long quantity, long threshold) {
        return switch (this) {
            case LT -> quantity < threshold;
            case LE -> quantity <= threshold;
            case EQ -> quantity == threshold;
            case GE -> quantity >= threshold;
            case GT -> quantity > threshold;
        };
    }
}
