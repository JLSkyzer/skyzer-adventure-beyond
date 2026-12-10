package fr.eriniumgroup.skyzer.chronicles.model;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;

import java.util.Locale;

/** Toutes les dépendances ({@code all}) ou au moins une ({@code any}). */
public enum DependencyMode {
    ALL, ANY;

    public static final Codec<DependencyMode> CODEC = Codec.STRING.comapFlatMap(s -> switch (s) {
        case "all" -> DataResult.success(ALL);
        case "any" -> DataResult.success(ANY);
        default -> DataResult.error(() -> "mode de dépendance inconnu : " + s);
    }, DependencyMode::id);

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
