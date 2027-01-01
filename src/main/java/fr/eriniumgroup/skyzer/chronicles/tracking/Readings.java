package fr.eriniumgroup.skyzer.chronicles.tracking;

import fr.eriniumgroup.skyzer.chronicles.objective.FluidObjective;
import fr.eriniumgroup.skyzer.chronicles.objective.PlaceObjective;
import fr.eriniumgroup.skyzer.chronicles.objective.StatObjective;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluid;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Ce qu'un joueur porte ou a déjà fait, lu sans rien modifier. */
final class Readings {

    private Readings() {}

    /** Fluides dans les seaux et réservoirs portés, en mB. */
    static Map<Fluid, Long> fluids(ServerPlayer p) {
        Map<Fluid, Long> total = new HashMap<>();
        for (int slot = 0; slot < p.getInventory().getContainerSize(); slot++) {
            ItemStack stack = p.getInventory().getItem(slot);
            if (stack.isEmpty()) {
                continue;
            }
            var tanks = stack.copyWithCount(1).getCapability(ForgeCapabilities.FLUID_HANDLER_ITEM).resolve().orElse(null);
            for (int i = 0; tanks != null && i < tanks.getTanks(); i++) {
                FluidStack f = tanks.getFluidInTank(i);
                if (!f.isEmpty()) {
                    total.merge(f.getFluid(), (long) f.getAmount() * stack.getCount(), Long::sum);
                }
            }
        }
        return total;
    }

    @SuppressWarnings("deprecation")
    static boolean matches(Fluid f, FluidObjective o) {
        return o.fluid().map(id -> id.equals(ForgeRegistries.FLUIDS.getKey(f))).orElse(false)
                || o.fluidTag().map(tag -> f.is(TagKey.create(Registries.FLUID, tag))).orElse(false);
    }

    /** Énergie portée, en FE. */
    static long energy(ServerPlayer p) {
        long total = 0;
        for (int slot = 0; slot < p.getInventory().getContainerSize(); slot++) {
            ItemStack stack = p.getInventory().getItem(slot);
            if (!stack.isEmpty()) {
                total += stack.getCapability(ForgeCapabilities.ENERGY).map(e -> (long) e.getEnergyStored()).orElse(0L);
            }
        }
        return total;
    }

    static long stat(ServerPlayer p, StatObjective o) {
        ResourceLocation id = BuiltInRegistries.CUSTOM_STAT.get(o.stat());
        return id == null ? 0 : p.getStats().getValue(Stats.CUSTOM.get(id));
    }

    /** Blocs de ce genre déjà posés par ce joueur : le jeu les compte depuis toujours. */
    static long placed(ServerPlayer p, PlaceObjective o) {
        Set<Item> items = new HashSet<>();
        o.block().map(ForgeRegistries.BLOCKS::getValue).map(Block::asItem).ifPresent(items::add);
        o.blockTag().ifPresent(tag -> ForgeRegistries.BLOCKS.tags().getTag(TagKey.create(Registries.BLOCK, tag))
                .forEach(b -> items.add(b.asItem())));
        items.remove(Items.AIR);
        return items.stream().mapToLong(i -> p.getStats().getValue(Stats.ITEM_USED.get(i))).sum();
    }
}
