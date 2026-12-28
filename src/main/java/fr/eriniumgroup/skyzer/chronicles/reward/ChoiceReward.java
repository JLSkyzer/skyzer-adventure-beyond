package fr.eriniumgroup.skyzer.chronicles.reward;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fr.eriniumgroup.skyzer.chronicles.ChronicleRepository;
import fr.eriniumgroup.skyzer.chronicles.model.ChronicleCodecs;
import fr.eriniumgroup.skyzer.chronicles.model.RewardTable;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.economy.reward.Reward;
import fr.eriniumgroup.skyzer.economy.reward.RewardContext;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.Locale;

/**
 * Un lot d'une table, choisi par le joueur en réclamant sa quête. Remise sans personne pour choisir (courrier, autre
 * système) : un lot est tiré au sort dans la même table.
 */
public record ChoiceReward(String table) implements Reward {

    public static final String TYPE = "choice";

    public static final Codec<ChoiceReward> CODEC = RecordCodecBuilder.<ChoiceReward>mapCodec(i -> i.group(
            ChronicleCodecs.ID.fieldOf("table").forGetter(ChoiceReward::table)).apply(i, ChoiceReward::new)).codec();

    @Override
    public String type() {
        return TYPE;
    }

    /** Les récompenses du lot de ce rang ; vide s'il n'existe pas. */
    public List<Reward> lot(int index) {
        RewardTable t = ChronicleRepository.get().definitions().rewardTables().get(table);
        return t == null || index < 0 || index >= t.entries().size() ? List.of() : t.entries().get(index).rewards();
    }

    @Override
    public void apply(ServerPlayer player, RewardContext ctx) {
        new RewardTableReward(table, 1).apply(player, ctx);
    }

    @Override
    public boolean available(MinecraftServer server) {
        return new RewardTableReward(table, 1).available(server);
    }

    @Override
    public Component describe(Locale locale) {
        return Texts.tr("chronicles.reward.choice");
    }

    @Override
    public ItemStack icon() {
        return new ItemStack(Items.CHEST);
    }
}
