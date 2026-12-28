package fr.eriniumgroup.skyzer.chronicles.model;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.List;

/** Dépendances d'une quête ; {@code count} ne sert qu'au mode « un nombre choisi ». */
public record Dependencies(DependencyMode mode, List<String> quests, int count) {

    public static final int MAX = 32;
    public static final Dependencies NONE = new Dependencies(DependencyMode.ALL, List.of());

    public static final Codec<Dependencies> CODEC = RecordCodecBuilder.<Dependencies>mapCodec(i -> i.group(
            ChronicleCodecs.def(DependencyMode.CODEC, "mode", DependencyMode.ALL).forGetter(Dependencies::mode),
            ChronicleCodecs.def(ChronicleCodecs.list(ChronicleCodecs.ID, 0, MAX), "quests", List.<String>of())
                    .forGetter(Dependencies::quests),
            ChronicleCodecs.def(Codec.intRange(1, MAX), "count", 1).forGetter(Dependencies::count)).apply(i, Dependencies::new)).codec();

    public Dependencies {
        quests = List.copyOf(quests);
    }

    public Dependencies(DependencyMode mode, List<String> quests) {
        this(mode, quests, 1);
    }

    public Dependencies with(List<String> others) {
        return new Dependencies(mode, others, count);
    }

    /** Combien de ces quêtes doivent être finies. */
    public int need() {
        return switch (mode) {
            case ALL -> quests.size();
            case ANY -> Math.min(1, quests.size());
            case COUNT -> Math.min(count, quests.size());
        };
    }
}
