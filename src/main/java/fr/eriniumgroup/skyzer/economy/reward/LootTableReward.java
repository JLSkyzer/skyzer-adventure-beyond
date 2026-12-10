package fr.eriniumgroup.skyzer.economy.reward;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

import java.util.Locale;

/** Tire dans une table de butin ({@code rolls} fois, 1 à 16). */
public record LootTableReward(ResourceLocation table, int rolls) implements Reward {

    public static final Codec<LootTableReward> CODEC = RecordCodecBuilder.<LootTableReward>mapCodec(i -> i.group(
            ResourceLocation.CODEC.fieldOf("table").forGetter(LootTableReward::table),
            RewardTypes.strict(Codec.intRange(1, 16), "rolls", 1).forGetter(LootTableReward::rolls)).apply(i, LootTableReward::new)).codec();

    @Override
    public String type() {
        return "loot_table";
    }

    @Override
    public void apply(ServerPlayer player, RewardContext ctx) {
        LootTable t = player.server.getLootData().getLootTable(table);
        if (t == LootTable.EMPTY) {
            SkyzerBeyond.LOGGER.warn("[skyzer_beyond] récompense : table de butin absente {}", table);
            return;
        }
        ServerLevel level = player.serverLevel();
        LootParams params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, player.position())
                .withOptionalParameter(LootContextParams.THIS_ENTITY, player).create(LootContextParamSets.CHEST);
        for (int i = 0; i < rolls; i++) {
            t.getRandomItems(params).forEach(ctx::giveItem);
        }
    }

    @Override
    public boolean available(MinecraftServer server) {
        return server.getLootData().getLootTable(table) != LootTable.EMPTY;
    }

    @Override
    public Component describe(Locale locale) {
        return Component.translatable("skyzer_beyond.economy.reward.loot", rolls);
    }

    @Override
    public ItemStack icon() {
        return new ItemStack(Items.CHEST);
    }
}
