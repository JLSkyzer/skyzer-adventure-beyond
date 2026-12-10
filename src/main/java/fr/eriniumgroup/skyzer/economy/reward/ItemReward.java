package fr.eriniumgroup.skyzer.economy.reward;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Locale;
import java.util.Optional;

/** Un objet, en quantité (1 à 6 400, découpée en piles). */
public record ItemReward(ResourceLocation item, int count, Optional<String> nbt) implements Reward {

    public static final Codec<ItemReward> CODEC = RecordCodecBuilder.<ItemReward>mapCodec(i -> i.group(
            ResourceLocation.CODEC.fieldOf("item").forGetter(ItemReward::item),
            Codec.intRange(1, 6_400).fieldOf("count").forGetter(ItemReward::count),
            Codec.STRING.optionalFieldOf("nbt").forGetter(ItemReward::nbt)).apply(i, ItemReward::new)).codec();

    @Override
    public String type() {
        return "item";
    }

    private ItemStack one(int n) {
        Item it = ForgeRegistries.ITEMS.getValue(item);
        if (it == null || it == Items.AIR) {
            return ItemStack.EMPTY;
        }
        ItemStack s = new ItemStack(it, n);
        if (nbt.isPresent()) {
            try {
                CompoundTag t = TagParser.parseTag(nbt.get());
                s.setTag(t);
            } catch (Exception e) {
                SkyzerBeyond.LOGGER.warn("[skyzer_beyond] récompense : NBT illisible pour {}", item);
            }
        }
        return s;
    }

    @Override
    public void apply(ServerPlayer player, RewardContext ctx) {
        ItemStack probe = one(1);
        if (probe.isEmpty()) {
            SkyzerBeyond.LOGGER.warn("[skyzer_beyond] récompense : objet inconnu {}", item);
            return;
        }
        int max = probe.getMaxStackSize();
        for (int left = count; left > 0; ) {
            int n = Math.min(max, left);
            ctx.giveItem(one(n));
            left -= n;
        }
    }

    @Override
    public boolean available(MinecraftServer server) {
        if (!ForgeRegistries.ITEMS.containsKey(item) || one(1).isEmpty()) {
            return false;
        }
        try {
            if (nbt.isPresent()) {
                TagParser.parseTag(nbt.get());
            }
        } catch (Exception e) {
            return false;
        }
        return true;
    }

    @Override
    public Component describe(Locale locale) {
        return Component.literal(count + " × ").append(icon().getHoverName());
    }

    @Override
    public ItemStack icon() {
        ItemStack s = one(1);
        return s.isEmpty() ? new ItemStack(Items.BARRIER) : s;
    }
}
