package fr.eriniumgroup.skyzer.chronicles.model;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.List;

/** Table de récompenses ({@code reward_tables/<id>.json}). */
public record RewardTable(String id, LocalizedText title, List<RewardTableEntry> entries) {

    public static final Codec<RewardTable> CODEC = RecordCodecBuilder.<RewardTable>mapCodec(i -> i.group(
            ChronicleCodecs.ID.fieldOf("id").forGetter(RewardTable::id),
            LocalizedText.CODEC.fieldOf("title").forGetter(RewardTable::title),
            ChronicleCodecs.list(RewardTableEntry.CODEC, 1, 64).fieldOf("entries").forGetter(RewardTable::entries)
    ).apply(i, RewardTable::new)).codec();

    public RewardTable {
        entries = List.copyOf(entries);
    }
}
