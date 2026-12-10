package fr.eriniumgroup.skyzer.chronicles.model;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.List;

/** Groupe de chapitres ; tous les groupes vivent dans {@code groups.json}. */
public record ChapterGroup(String id, LocalizedText title, int order, String color) {

    public static final Codec<ChapterGroup> CODEC = RecordCodecBuilder.<ChapterGroup>mapCodec(i -> i.group(
            ChronicleCodecs.ID.fieldOf("id").forGetter(ChapterGroup::id),
            LocalizedText.CODEC.fieldOf("title").forGetter(ChapterGroup::title),
            ChronicleCodecs.def(Codec.intRange(-10_000, 10_000), "order", 0).forGetter(ChapterGroup::order),
            ChronicleCodecs.def(ChronicleCodecs.COLOR_CODEC, "color", Quest.DEFAULT_BORDER).forGetter(ChapterGroup::color)
    ).apply(i, ChapterGroup::new)).codec();

    public static final Codec<List<ChapterGroup>> LIST = ChronicleCodecs.list(CODEC, 0, 64);
}
