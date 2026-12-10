package fr.eriniumgroup.skyzer.contracts.reward;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fr.eriniumgroup.skyzer.contracts.ContractsFiles;
import fr.eriniumgroup.skyzer.contracts.profile.CosmeticService;
import fr.eriniumgroup.skyzer.economy.reward.Reward;
import fr.eriniumgroup.skyzer.economy.reward.RewardContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.Locale;

/** Débloque un élément défini dans les fichiers (« cosmetic »). */
public record CosmeticReward(String id) implements Reward {

    public static final Codec<CosmeticReward> CODEC = RecordCodecBuilder.<CosmeticReward>mapCodec(i -> i.group(
            Codec.STRING.fieldOf("id").forGetter(CosmeticReward::id)).apply(i, CosmeticReward::new)).codec();

    @Override
    public String type() {
        return "cosmetic";
    }

    @Override
    public void apply(ServerPlayer player, RewardContext ctx) {
        CosmeticService.get(player.server).unlock(player.getUUID(), id);
    }

    @Override
    public boolean available(MinecraftServer server) {
        return ContractsFiles.get().cosmetics().containsKey(id);
    }

    @Override
    public Component describe(Locale locale) {
        var def = ContractsFiles.get().cosmetics().get(id);
        String lang = "fr".equals(locale.getLanguage()) ? "fr_fr" : "en_us";
        return Component.translatable("skyzer_beyond.contracts.reward.cosmetic",
                def == null ? Component.literal(id) : def.name().toComponent(lang));
    }

    @Override
    public ItemStack icon() {
        return new ItemStack(Items.AMETHYST_SHARD);
    }
}
