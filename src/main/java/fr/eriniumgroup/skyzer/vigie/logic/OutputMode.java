package fr.eriniumgroup.skyzer.vigie.logic;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;

import java.util.Locale;

/** Sortie redstone : tout ou rien (15 / 0) ou analogique (0 à 15 entre deux bornes). */
public enum OutputMode {
    BINARY, ANALOG;

    public static final Codec<OutputMode> CODEC = Codec.STRING.comapFlatMap(s -> {
        for (OutputMode m : values()) {
            if (m.key().equals(s)) {
                return DataResult.success(m);
            }
        }
        return DataResult.error(() -> "mode de sortie inconnu : " + s);
    }, OutputMode::key);

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }
}
