package fr.eriniumgroup.skyzer.messenger.auto;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fr.eriniumgroup.skyzer.shop.CartLine;
import net.minecraft.core.Direction;

import java.util.List;

/** Réglages d'un terminal d'achat automatique. */
public record AutoOrderSettings(List<CartLine> lines, AutoTriggerMode trigger, int threshold, Direction outputFace,
                                boolean allowComputer) {

    public static final int MAX_LINES = 9;
    public static final int MAX_COUNT = 4096;
    public static final int MAX_THRESHOLD = 1_000_000;

    public static final AutoOrderSettings DEFAULT =
            new AutoOrderSettings(List.of(), AutoTriggerMode.REDSTONE_RISING, 64, Direction.DOWN, false);

    static final Codec<CartLine> LINE = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("article").forGetter(CartLine::articleId),
            Codec.intRange(1, MAX_COUNT).fieldOf("count").forGetter(CartLine::count)
    ).apply(i, CartLine::new));

    public static final Codec<AutoOrderSettings> CODEC = RecordCodecBuilder.create(i -> i.group(
            LINE.listOf().comapFlatMap(l -> l.size() <= MAX_LINES ? DataResult.success(l)
                    : DataResult.error(() -> "trop de lignes : " + l.size()), l -> l).fieldOf("lines")
                    .forGetter(AutoOrderSettings::lines),
            AutoTriggerMode.CODEC.fieldOf("trigger").forGetter(AutoOrderSettings::trigger),
            Codec.intRange(1, MAX_THRESHOLD).fieldOf("threshold").forGetter(AutoOrderSettings::threshold),
            Direction.CODEC.fieldOf("outputFace").forGetter(AutoOrderSettings::outputFace),
            Codec.BOOL.optionalFieldOf("allowComputer", false).forGetter(AutoOrderSettings::allowComputer)
    ).apply(i, AutoOrderSettings::new));

    public AutoOrderSettings {
        lines = List.copyOf(lines);
    }

    /** Vrai si les valeurs tiennent dans les bornes (un réglage reçu d'un client est refusé sinon). */
    public boolean valid() {
        return lines.size() <= MAX_LINES && threshold >= 1 && threshold <= MAX_THRESHOLD
                && lines.stream().allMatch(l -> !l.articleId().isEmpty() && l.count() >= 1 && l.count() <= MAX_COUNT);
    }
}
