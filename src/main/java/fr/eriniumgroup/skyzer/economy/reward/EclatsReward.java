package fr.eriniumgroup.skyzer.economy.reward;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fr.eriniumgroup.skyzer.economy.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.Locale;

/** Des Éclats, en centimes, crédités sur le compte. */
public record EclatsReward(long cents) implements Reward {

    public static final Codec<EclatsReward> CODEC = RecordCodecBuilder.<EclatsReward>mapCodec(i -> i.group(
            Codec.LONG.flatXmap(RewardTypes::positiveCents, com.mojang.serialization.DataResult::success).fieldOf("cents").forGetter(EclatsReward::cents))
            .apply(i, EclatsReward::new)).codec();

    @Override
    public String type() {
        return "eclats";
    }

    @Override
    public void apply(ServerPlayer player, RewardContext ctx) {
        EconomyService.get(player.server).credit(player.getUUID(), cents, TxType.REWARD, ctx.ref());
    }

    @Override
    public Component describe(Locale locale) {
        return Component.literal(Money.format(cents, locale));
    }

    @Override
    public ItemStack icon() {
        return new ItemStack(EconomyContent.CURRENCY.get(Denomination.COIN_50).get());
    }
}
