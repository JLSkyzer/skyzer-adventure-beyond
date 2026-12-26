package fr.eriniumgroup.skyzer.economy.reward;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.Locale;

/** Points et/ou niveaux d'expérience (au moins un > 0). */
public record XpReward(int points, int levels) implements Reward {

    public static final Codec<XpReward> CODEC = RecordCodecBuilder.<XpReward>mapCodec(i -> i.group(
            RewardTypes.strict(Codec.intRange(0, 1_000_000), "points", 0).forGetter(XpReward::points),
            RewardTypes.strict(Codec.intRange(0, 1_000), "levels", 0).forGetter(XpReward::levels)).apply(i, XpReward::new))
            .flatXmap(r -> r.points() > 0 || r.levels() > 0 ? DataResult.success(r) : DataResult.error(() -> "empty xp"), DataResult::success).codec();

    @Override
    public String type() {
        return "xp";
    }

    @Override
    public void apply(ServerPlayer player, RewardContext ctx) {
        if (points > 0) {
            player.giveExperiencePoints(points);
        }
        if (levels > 0) {
            player.giveExperienceLevels(levels);
        }
    }

    @Override
    public Component describe(Locale locale) {
        if (levels == 0) {
            return Component.translatable("skyzer_beyond.economy.reward.xp_points", points);
        }
        if (points == 0) {
            return Component.translatable("skyzer_beyond.economy.reward.xp_levels", levels);
        }
        return Component.translatable("skyzer_beyond.economy.reward.xp", points, levels);
    }

    @Override
    public ItemStack icon() {
        return new ItemStack(Items.EXPERIENCE_BOTTLE);
    }
}
