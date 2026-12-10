package fr.eriniumgroup.skyzer.chronicles.tracking;

import fr.eriniumgroup.skyzer.chronicles.objective.ItemObjective;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Objects;
import java.util.Optional;

/** Correspondance entre une pile et un objectif (identifiant ou tag, NBT inclus ou exact). */
public final class ItemMatch {

    private ItemMatch() {}

    public static boolean matches(Optional<ResourceLocation> item, Optional<ResourceLocation> tag, ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        if (item.isPresent()) {
            return item.get().equals(ForgeRegistries.ITEMS.getKey(stack.getItem()));
        }
        return tag.map(t -> stack.is(TagKey.create(Registries.ITEM, t))).orElse(false);
    }

    public static boolean matches(ItemObjective o, ItemStack stack) {
        if (!matches(o.item(), o.tag(), stack)) {
            return false;
        }
        if (o.strictNbt()) {
            return Objects.equals(stack.getTag(), o.nbt().orElse(null));
        }
        return o.nbt().map(n -> NbtUtils.compareNbt(n, stack.getTag(), true)).orElse(true);
    }

    public static long count(Inventory inventory, ItemObjective o) {
        long n = 0;
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack s = inventory.getItem(i);
            if (matches(o, s)) {
                n += s.getCount();
            }
        }
        return n;
    }
}
