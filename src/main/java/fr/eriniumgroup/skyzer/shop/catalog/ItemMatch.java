package fr.eriniumgroup.skyzer.shop.catalog;

import com.mojang.serialization.Codec;

import java.util.Locale;

/** Correspondance d'un objet avec un article : id et NBT égaux, ou id seul. */
public enum ItemMatch {
    STRICT, ID;

    public static final Codec<ItemMatch> CODEC = Codec.STRING.comapFlatMap(s -> {
        for (ItemMatch m : values()) {
            if (m.name().equalsIgnoreCase(s)) {
                return com.mojang.serialization.DataResult.success(m);
            }
        }
        return com.mojang.serialization.DataResult.error(() -> "correspondance inconnue : " + s);
    }, m -> m.name().toLowerCase(Locale.ROOT));
}
