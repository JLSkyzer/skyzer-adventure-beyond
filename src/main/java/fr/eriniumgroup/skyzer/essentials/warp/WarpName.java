package fr.eriniumgroup.skyzer.essentials.warp;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;

import java.util.regex.Pattern;

/** Règle du nom d'un warp (pure : testable sans amorcer Minecraft). */
public final class WarpName {

    public static final Pattern PATTERN = Pattern.compile("[a-z0-9_]{1,32}");

    public static final Codec<String> CODEC = Codec.STRING.flatXmap(WarpName::check, WarpName::check);

    private WarpName() {}

    private static DataResult<String> check(String s) {
        return PATTERN.matcher(s).matches() ? DataResult.success(s) : DataResult.error(() -> "nom de warp invalide : " + s);
    }
}
