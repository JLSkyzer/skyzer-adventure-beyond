package fr.eriniumgroup.skyzer.shop.catalog;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;

/**
 * Réglages du marché vivant propres à un article (§8), tous facultatifs :
 * {@code "market": {"referenceVolume": 4000, "recoveryPercentPerHour": 25, "floorPercent": 40, "disabled": false}}.
 * Absent = réglage global du serveur.
 */
public record ArticleMarket(OptionalLong referenceVolume, OptionalInt recoveryPercentPerHour, OptionalInt floorPercent,
                            boolean disabled) {

    public static final long MAX_REFERENCE = 1_000_000_000L;

    public static final Codec<ArticleMarket> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.LONG.comapFlatMap(v -> v >= 1 && v <= MAX_REFERENCE
                            ? com.mojang.serialization.DataResult.success(v)
                            : com.mojang.serialization.DataResult.error(() -> "volume de référence hors bornes : " + v), v -> v)
                    .optionalFieldOf("referenceVolume").xmap(
                            o -> o.map(OptionalLong::of).orElse(OptionalLong.empty()),
                            o -> o.isPresent() ? Optional.of(o.getAsLong()) : Optional.<Long>empty())
                    .forGetter(ArticleMarket::referenceVolume),
            optInt("recoveryPercentPerHour", 1, 100).forGetter(ArticleMarket::recoveryPercentPerHour),
            optInt("floorPercent", 0, 100).forGetter(ArticleMarket::floorPercent),
            Codec.BOOL.optionalFieldOf("disabled", false).forGetter(ArticleMarket::disabled)
    ).apply(i, ArticleMarket::new));

    private static com.mojang.serialization.MapCodec<OptionalInt> optInt(String field, int min, int max) {
        return Codec.intRange(min, max).optionalFieldOf(field).xmap(
                o -> o.map(OptionalInt::of).orElse(OptionalInt.empty()),
                o -> o.isPresent() ? Optional.of(o.getAsInt()) : Optional.<Integer>empty());
    }

    /** Rien n'est surchargé : inutile de l'écrire dans le catalogue. */
    public boolean isDefault() {
        return referenceVolume.isEmpty() && recoveryPercentPerHour.isEmpty() && floorPercent.isEmpty() && !disabled;
    }
}
