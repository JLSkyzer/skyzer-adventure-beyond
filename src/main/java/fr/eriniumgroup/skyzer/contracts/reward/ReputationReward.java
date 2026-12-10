package fr.eriniumgroup.skyzer.contracts.reward;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fr.eriniumgroup.skyzer.core.progress.ReputationService;
import fr.eriniumgroup.skyzer.core.progress.SkyzerOrder;
import fr.eriniumgroup.skyzer.economy.reward.Reward;
import fr.eriniumgroup.skyzer.economy.reward.RewardContext;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.Locale;

/** Réputation auprès d'un Ordre. */
public record ReputationReward(String order, int amount) implements Reward {

    public static final Codec<ReputationReward> CODEC = RecordCodecBuilder.<ReputationReward>mapCodec(i -> i.group(
            Codec.STRING.flatXmap(s -> SkyzerOrder.byId(s).isPresent() ? DataResult.success(s)
                    : DataResult.error(() -> "Ordre inconnu : " + s), DataResult::success)
                    .fieldOf("order").forGetter(ReputationReward::order),
            Codec.intRange(1, 1_000_000).fieldOf("amount").forGetter(ReputationReward::amount))
            .apply(i, ReputationReward::new)).codec();

    @Override
    public String type() {
        return "reputation";
    }

    @Override
    public void apply(ServerPlayer player, RewardContext ctx) {
        SkyzerOrder.byId(order).ifPresent(o ->
                ReputationService.get(player.server).add(player.getUUID(), o, amount, ctx.ref()));
    }

    @Override
    public Component describe(Locale locale) {
        return Component.translatable("skyzer_beyond.contracts.reward.reputation", amount,
                Component.translatable("skyzer_beyond.order." + order));
    }

    @Override
    public ItemStack icon() {
        return new ItemStack(Items.EMERALD);
    }
}
