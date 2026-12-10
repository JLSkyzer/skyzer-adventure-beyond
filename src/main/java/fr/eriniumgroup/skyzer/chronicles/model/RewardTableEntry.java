package fr.eriniumgroup.skyzer.chronicles.model;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fr.eriniumgroup.skyzer.economy.reward.Reward;

import java.util.List;

/** Une entrée pondérée d'une table de récompenses. */
public record RewardTableEntry(int weight, List<Reward> rewards) {

    public static final Codec<RewardTableEntry> CODEC = RecordCodecBuilder.<RewardTableEntry>mapCodec(i -> i.group(
            Codec.intRange(1, 1_000_000).fieldOf("weight").forGetter(RewardTableEntry::weight),
            ChronicleCodecs.list(Reward.CODEC, 1, Quest.MAX_REWARDS).fieldOf("rewards").forGetter(RewardTableEntry::rewards)
    ).apply(i, RewardTableEntry::new)).codec();

    public RewardTableEntry {
        rewards = List.copyOf(rewards);
    }
}
