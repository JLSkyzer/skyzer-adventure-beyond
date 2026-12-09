package fr.eriniumgroup.skyzer.spawn.tavern;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

/**
 * Boisson ou plat de la taverne. Les effets sont relus dans le NBT puis revalidés par {@link TavernEffectRules} à la consommation :
 * un objet ancien ou modifié ne dépasse jamais la règle.
 */
public final class TavernItem extends Item {

    private final boolean drink;

    public TavernItem(boolean drink) {
        super(new Item.Properties().stacksTo(16));
        this.drink = drink;
    }

    public static ItemStack stack(net.minecraft.world.item.Item item, TavernEntry e, int count) {
        ItemStack s = new ItemStack(item, count);
        CompoundTag tag = s.getOrCreateTag();
        tag.putString("TavernId", e.id());
        CompoundTag names = new CompoundTag();
        e.name().forEach(names::putString);
        tag.put("Name", names);
        tag.putInt("Nutrition", e.nutrition());
        tag.putFloat("Saturation", e.saturation());
        ListTag effects = new ListTag();
        for (TavernEntry.EffectSpec spec : e.effects()) {
            CompoundTag t = new CompoundTag();
            t.putString("id", spec.effect().toString());
            t.putInt("amplifier", spec.amplifier());
            t.putInt("duration", spec.durationTicks());
            effects.add(t);
        }
        tag.put("Effects", effects);
        return s;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return drink ? UseAnim.DRINK : UseAnim.EAT;
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return 32;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(player.getItemInHand(hand));
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (!level.isClientSide && entity instanceof ServerPlayer p) {
            CompoundTag tag = stack.getTag();
            if (tag != null) {
                p.getFoodData().eat(Math.max(0, Math.min(tag.getInt("Nutrition"), 20)), Math.max(0f, Math.min(tag.getFloat("Saturation"), 1f)));
                int max = TavernConfig.maxEffectTicks();
                for (Tag t : tag.getList("Effects", Tag.TAG_COMPOUND)) {
                    CompoundTag c = (CompoundTag) t;
                    ResourceLocation id = ResourceLocation.tryParse(c.getString("id"));
                    if (id == null) {
                        continue;
                    }
                    var spec = new TavernEffectRules.EffectSpec(id, c.getInt("amplifier"), c.getInt("duration"));
                    if (TavernEffectRules.violation(spec, TavernCatalog.vanillaPotions(), max).isPresent()) {
                        continue;
                    }
                    MobEffect effect = BuiltInRegistries.MOB_EFFECT.get(id);
                    if (effect != null) {
                        p.addEffect(new MobEffectInstance(effect, spec.durationTicks(), spec.amplifier()));
                    }
                }
            }
            if (!p.getAbilities().instabuild) {
                stack.shrink(1);
            }
        }
        return stack;
    }

    @Override
    public net.minecraft.network.chat.Component getName(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag != null && tag.contains("Name")) {
            CompoundTag n = tag.getCompound("Name");
            String text = n.contains("en_us") ? n.getString("en_us") : n.getAllKeys().stream().findFirst().map(n::getString).orElse("");
            if (!text.isEmpty()) {
                return net.minecraft.network.chat.Component.literal(text);
            }
        }
        return super.getName(stack);
    }
}
