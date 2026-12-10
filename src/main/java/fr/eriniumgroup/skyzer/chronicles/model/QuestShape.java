package fr.eriniumgroup.skyzer.chronicles.model;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;

import java.util.Locale;

/** Forme d'une quête sur le canevas ({@code HEXAGON} est la forme emblème). */
public enum QuestShape {
    SQUARE, CIRCLE, DIAMOND, HEXAGON, GEAR, STAR, TRIANGLE;

    public static final Codec<QuestShape> CODEC = Codec.STRING.comapFlatMap(s -> {
        for (QuestShape v : values()) {
            if (v.id().equals(s)) {
                return DataResult.success(v);
            }
        }
        return DataResult.error(() -> "forme inconnue : " + s);
    }, QuestShape::id);

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
