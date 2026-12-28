package fr.eriniumgroup.skyzer.economy.reward;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.economy.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.Locale;

/**
 * Des Éclats, en centimes, crédités sur le compte. {@code crew} : une seule fois pour tout l'Équipage, dans sa Caisse
 * (quêtes des Chroniques ; ailleurs ou sans Équipage, le joueur les reçoit).
 */
public record EclatsReward(long cents, boolean crew) implements Reward {

    public static final Codec<EclatsReward> CODEC = RecordCodecBuilder.<EclatsReward>mapCodec(i -> i.group(
            Codec.LONG.flatXmap(RewardTypes::positiveCents, com.mojang.serialization.DataResult::success).fieldOf("cents").forGetter(EclatsReward::cents),
            RewardTypes.strict(Codec.BOOL, "crew", false).forGetter(EclatsReward::crew))
            .apply(i, EclatsReward::new)).codec();

    public EclatsReward(long cents) {
        this(cents, false);
    }

    @Override
    public String type() {
        return "eclats";
    }

    @Override
    public void apply(ServerPlayer player, RewardContext ctx) {
        if (!ctx.mailCents(cents)) {
            EconomyService.get(player.server).credit(player.getUUID(), cents, TxType.REWARD, ctx.ref());
        }
    }

    @Override
    public Component describe(Locale locale) {
        String amount = Money.format(cents, locale);
        return crew ? Texts.tr("economy.reward.crew", amount) : Component.literal(amount);
    }

    @Override
    public ItemStack icon() {
        return new ItemStack(EconomyContent.CURRENCY.get(Denomination.COIN_50).get());
    }
}
