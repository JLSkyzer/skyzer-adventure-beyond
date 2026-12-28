package fr.eriniumgroup.skyzer.chronicles.model;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;

import java.util.Locale;

/** Toutes les dépendances ({@code all}), au moins une ({@code any}) ou un nombre choisi ({@code count}). */
public enum DependencyMode {
    ALL, ANY, COUNT;

    public static final Codec<DependencyMode> CODEC = Codec.STRING.comapFlatMap(s -> switch (s) {
        case "all" -> DataResult.success(ALL);
        case "any" -> DataResult.success(ANY);
        case "count" -> DataResult.success(COUNT);
        default -> DataResult.error(() -> "unknown dependency mode: " + s);
    }, DependencyMode::id);

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
