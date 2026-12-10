package fr.eriniumgroup.skyzer.chronicles.model;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.List;

/** Dépendances d'une quête. */
public record Dependencies(DependencyMode mode, List<String> quests) {

    public static final int MAX = 32;
    public static final Dependencies NONE = new Dependencies(DependencyMode.ALL, List.of());

    public static final Codec<Dependencies> CODEC = RecordCodecBuilder.<Dependencies>mapCodec(i -> i.group(
            ChronicleCodecs.def(DependencyMode.CODEC, "mode", DependencyMode.ALL).forGetter(Dependencies::mode),
            ChronicleCodecs.def(ChronicleCodecs.list(ChronicleCodecs.ID, 0, MAX), "quests", List.<String>of())
                    .forGetter(Dependencies::quests)).apply(i, Dependencies::new)).codec();

    public Dependencies {
        quests = List.copyOf(quests);
    }
}
