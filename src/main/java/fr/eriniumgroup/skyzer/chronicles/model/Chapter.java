package fr.eriniumgroup.skyzer.chronicles.model;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/** Un chapitre ({@code chapters/<id>/chapter.json}) ; {@code act} 0 = hors Acte. */
public record Chapter(String id, LocalizedText title, LocalizedText description, QuestIcon icon, String group, int act,
                      int order, boolean hidden, int revision) {

    public static final Codec<Chapter> CODEC = RecordCodecBuilder.<Chapter>mapCodec(i -> i.group(
            ChronicleCodecs.ID.fieldOf("id").forGetter(Chapter::id),
            LocalizedText.CODEC.fieldOf("title").forGetter(Chapter::title),
            LocalizedText.CODEC.fieldOf("description").forGetter(Chapter::description),
            QuestIcon.CODEC.fieldOf("icon").forGetter(Chapter::icon),
            ChronicleCodecs.ID.fieldOf("group").forGetter(Chapter::group),
            ChronicleCodecs.def(Codec.intRange(0, 3), "act", 0).forGetter(Chapter::act),
            ChronicleCodecs.def(Codec.intRange(-10_000, 10_000), "order", 0).forGetter(Chapter::order),
            ChronicleCodecs.def(Codec.BOOL, "hidden", false).forGetter(Chapter::hidden),
            ChronicleCodecs.def(Codec.intRange(0, Integer.MAX_VALUE), "revision", 0).forGetter(Chapter::revision)
    ).apply(i, Chapter::new)).codec();

    public Chapter withRevision(int r) {
        return new Chapter(id, title, description, icon, group, act, order, hidden, r);
    }
}
