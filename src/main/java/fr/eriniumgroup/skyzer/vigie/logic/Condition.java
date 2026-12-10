package fr.eriniumgroup.skyzer.vigie.logic;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/** « quantité de {@code item} {@code op} {@code threshold} ». */
public record Condition(WatchedItem item, Comparison op, long threshold) {

    public static final Codec<Condition> CODEC = RecordCodecBuilder.create(i -> i.group(
            WatchedItem.CODEC.fieldOf("item").forGetter(Condition::item),
            Comparison.CODEC.fieldOf("op").forGetter(Condition::op),
            Codec.LONG.fieldOf("threshold").forGetter(Condition::threshold)
    ).apply(i, Condition::new));
}
