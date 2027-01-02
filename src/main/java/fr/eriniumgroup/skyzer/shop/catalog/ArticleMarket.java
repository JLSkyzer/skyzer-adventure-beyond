package fr.eriniumgroup.skyzer.shop.catalog;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;

/**
 * Réglages du marché vivant propres à un article (§8), tous facultatifs :
 * {@code "market": {"referenceVolume": 4000, "recoveryPercentPerHour": 25, "floorPercent": 40, "disabled": false,
 * "restockPerDay": 10, "dailySellLimit": 64, "buyReferenceVolume": 8000, "buyCapPercent": 300}}.
 * Absent = réglage global du serveur.
 */
public record ArticleMarket(OptionalLong referenceVolume, OptionalInt recoveryPercentPerHour, OptionalInt floorPercent,
                            boolean disabled, OptionalInt restockPerDay, OptionalInt dailySellLimit,
                            OptionalLong buyReferenceVolume, OptionalInt buyCapPercent) {

    public static final int MAX_PER_DAY = 1_000_000;

    public static final int MAX_CAP = 10_000;

    /** Achat réglé comme le rachat. */
    public ArticleMarket(OptionalLong referenceVolume, OptionalInt recoveryPercentPerHour, OptionalInt floorPercent, boolean disabled,
                         OptionalInt restockPerDay, OptionalInt dailySellLimit) {
        this(referenceVolume, recoveryPercentPerHour, floorPercent, disabled, restockPerDay, dailySellLimit, OptionalLong.empty(),
                OptionalInt.empty());
    }

    /** Sans réassort ni limite de vente propres. */
    public ArticleMarket(OptionalLong referenceVolume, OptionalInt recoveryPercentPerHour, OptionalInt floorPercent, boolean disabled) {
        this(referenceVolume, recoveryPercentPerHour, floorPercent, disabled, OptionalInt.empty(), OptionalInt.empty());
    }

    public static final long MAX_REFERENCE = 1_000_000_000L;

    public static final Codec<ArticleMarket> CODEC = RecordCodecBuilder.create(i -> i.group(
            optVolume("referenceVolume").forGetter(ArticleMarket::referenceVolume),
            optInt("recoveryPercentPerHour", 1, 100).forGetter(ArticleMarket::recoveryPercentPerHour),
            optInt("floorPercent", 0, 100).forGetter(ArticleMarket::floorPercent),
            Codec.BOOL.optionalFieldOf("disabled", false).forGetter(ArticleMarket::disabled),
            optInt("restockPerDay", 0, MAX_PER_DAY).forGetter(ArticleMarket::restockPerDay),
            optInt("dailySellLimit", 0, MAX_PER_DAY).forGetter(ArticleMarket::dailySellLimit),
            optVolume("buyReferenceVolume").forGetter(ArticleMarket::buyReferenceVolume),
            optInt("buyCapPercent", 100, MAX_CAP).forGetter(ArticleMarket::buyCapPercent)
    ).apply(i, ArticleMarket::new));

    private static com.mojang.serialization.MapCodec<OptionalLong> optVolume(String field) {
        return Codec.LONG.comapFlatMap(v -> v >= 1 && v <= MAX_REFERENCE
                        ? com.mojang.serialization.DataResult.success(v)
                        : com.mojang.serialization.DataResult.error(() -> "reference volume out of range: " + v), v -> v)
                .optionalFieldOf(field).xmap(
                        o -> o.map(OptionalLong::of).orElse(OptionalLong.empty()),
                        o -> o.isPresent() ? Optional.of(o.getAsLong()) : Optional.<Long>empty());
    }

    private static com.mojang.serialization.MapCodec<OptionalInt> optInt(String field, int min, int max) {
        return Codec.intRange(min, max).optionalFieldOf(field).xmap(
                o -> o.map(OptionalInt::of).orElse(OptionalInt.empty()),
                o -> o.isPresent() ? Optional.of(o.getAsInt()) : Optional.<Integer>empty());
    }

    /** Rien n'est surchargé : inutile de l'écrire dans le catalogue. */
    public boolean isDefault() {
        return referenceVolume.isEmpty() && recoveryPercentPerHour.isEmpty() && floorPercent.isEmpty() && !disabled
                && restockPerDay.isEmpty() && dailySellLimit.isEmpty() && buyReferenceVolume.isEmpty() && buyCapPercent.isEmpty();
    }
}
