package fr.eriniumgroup.skyzer.messenger.auto;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Direction;

/** Réglages d'un terminal d'expédition automatique. */
public record AutoShippingSettings(ShippingMode mode, int threshold, Direction inputFace, boolean allowComputer) {

    public static final int MAX_THRESHOLD = 1_000_000;

    public static final AutoShippingSettings DEFAULT =
            new AutoShippingSettings(ShippingMode.TOTAL_THRESHOLD, 256, Direction.DOWN, false);

    public static final Codec<AutoShippingSettings> CODEC = RecordCodecBuilder.create(i -> i.group(
            ShippingMode.CODEC.fieldOf("mode").forGetter(AutoShippingSettings::mode),
            Codec.intRange(1, MAX_THRESHOLD).fieldOf("threshold").forGetter(AutoShippingSettings::threshold),
            Direction.CODEC.fieldOf("inputFace").forGetter(AutoShippingSettings::inputFace),
            Codec.BOOL.optionalFieldOf("allowComputer", false).forGetter(AutoShippingSettings::allowComputer)
    ).apply(i, AutoShippingSettings::new));

    public boolean valid() {
        return threshold >= 1 && threshold <= MAX_THRESHOLD;
    }
}
