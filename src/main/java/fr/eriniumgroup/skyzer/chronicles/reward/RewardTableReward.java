package fr.eriniumgroup.skyzer.chronicles.reward;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.chronicles.ChronicleRepository;
import fr.eriniumgroup.skyzer.chronicles.model.ChronicleCodecs;
import fr.eriniumgroup.skyzer.chronicles.model.RewardTable;
import fr.eriniumgroup.skyzer.chronicles.model.RewardTableEntry;
import fr.eriniumgroup.skyzer.economy.reward.Reward;
import fr.eriniumgroup.skyzer.economy.reward.RewardContext;
import fr.eriniumgroup.skyzer.economy.reward.RewardGranter;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.Locale;

/** Tirages pondérés dans une table de récompenses. */
public record RewardTableReward(String table, int rolls) implements Reward {

    public static final String TYPE = "reward_table";

    public static final Codec<RewardTableReward> CODEC = RecordCodecBuilder.<RewardTableReward>mapCodec(i -> i.group(
            ChronicleCodecs.ID.fieldOf("table").forGetter(RewardTableReward::table),
            ChronicleCodecs.def(Codec.intRange(1, 16), "rolls", 1).forGetter(RewardTableReward::rolls)
    ).apply(i, RewardTableReward::new)).codec();

    @Override
    public String type() {
        return TYPE;
    }

    private RewardTable resolve() {
        return ChronicleRepository.get().definitions().rewardTables().get(table);
    }

    /** L'entrée tirée pour {@code ticket} dans {@code [0, somme des poids[}. */
    public static RewardTableEntry pick(List<RewardTableEntry> entries, long ticket) {
        long left = ticket;
        for (RewardTableEntry e : entries) {
            left -= e.weight();
            if (left < 0) {
                return e;
            }
        }
        return entries.get(entries.size() - 1);
    }

    @Override
    public void apply(ServerPlayer player, RewardContext ctx) {
        RewardTable t = resolve();
        if (t == null) {
            SkyzerBeyond.LOGGER.warn("[Chroniques] table de récompenses inconnue : {}", table);
            return;
        }
        long total = t.entries().stream().mapToLong(RewardTableEntry::weight).sum();
        RandomSource random = player.getRandom();
        for (int i = 0; i < rolls; i++) {
            long ticket = Math.floorMod(random.nextLong(), total);
            RewardGranter.grant(player, pick(t.entries(), ticket).rewards(), ctx.ref() + "/table:" + table);
        }
    }

    @Override
    public boolean available(MinecraftServer server) {
        RewardTable t = resolve();
        return t != null && t.entries().stream().flatMap(e -> e.rewards().stream()).allMatch(r -> r.available(server));
    }

    @Override
    public Component describe(Locale locale) {
        RewardTable t = resolve();
        Component name = t == null ? Component.literal(table)
                : t.title().toComponent("fr".equals(locale.getLanguage()) ? "fr_fr" : "en_us");
        return Component.literal(rolls + " × ").append(name);
    }

    @Override
    public ItemStack icon() {
        return new ItemStack(Items.CHEST);
    }
}
