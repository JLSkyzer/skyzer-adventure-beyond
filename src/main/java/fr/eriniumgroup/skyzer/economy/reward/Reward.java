package fr.eriniumgroup.skyzer.economy.reward;

import com.mojang.serialization.Codec;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.Locale;

/** Une récompense décrite en données (JSON) : donnée, jamais construite par concaténation de texte joueur. */
public interface Reward {

    Codec<Reward> CODEC = RewardTypes.CODEC;

    String type();

    void apply(ServerPlayer player, RewardContext ctx);

    Component describe(Locale locale);

    ItemStack icon();
}
