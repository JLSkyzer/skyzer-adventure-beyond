package fr.eriniumgroup.skyzer.contracts.reward;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fr.eriniumgroup.skyzer.contracts.ContractsFiles;
import fr.eriniumgroup.skyzer.contracts.profile.TitleService;
import fr.eriniumgroup.skyzer.economy.reward.Reward;
import fr.eriniumgroup.skyzer.economy.reward.RewardContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.Locale;

/** Débloque un élément défini dans les fichiers (« title »). */
public record TitleReward(String id) implements Reward {

    public static final Codec<TitleReward> CODEC = RecordCodecBuilder.<TitleReward>mapCodec(i -> i.group(
            Codec.STRING.fieldOf("id").forGetter(TitleReward::id)).apply(i, TitleReward::new)).codec();

    @Override
    public String type() {
        return "title";
    }

    @Override
    public void apply(ServerPlayer player, RewardContext ctx) {
        TitleService.get(player.server).unlock(player.getUUID(), id);
    }

    @Override
    public boolean available(MinecraftServer server) {
        return ContractsFiles.get().titles().containsKey(id);
    }

    @Override
    public Component describe(Locale locale) {
        var def = ContractsFiles.get().titles().get(id);
        String lang = "fr".equals(locale.getLanguage()) ? "fr_fr" : "en_us";
        return Component.translatable("skyzer_beyond.contracts.reward.title",
                def == null ? Component.literal(id) : def.text().toComponent(lang));
    }

    @Override
    public ItemStack icon() {
        return new ItemStack(Items.NAME_TAG);
    }
}
