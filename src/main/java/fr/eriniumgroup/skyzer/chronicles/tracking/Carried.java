package fr.eriniumgroup.skyzer.chronicles.tracking;

import fr.eriniumgroup.skyzer.chronicles.objective.FluidObjective;
import fr.eriniumgroup.skyzer.chronicles.objective.ItemObjective;
import fr.eriniumgroup.skyzer.chronicles.objective.PlaceObjective;
import fr.eriniumgroup.skyzer.chronicles.objective.StatObjective;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Ce qu'un joueur porte, relevé une seule fois par passage : mille quêtes qui demandent du bois ne recomptent pas mille fois
 * l'inventaire. Ne sert que le temps d'un passage.
 */
final class Carried {

    final ServerPlayer player;
    private final Map<ResourceLocation, List<ItemStack>> stacks = new LinkedHashMap<>();
    private final Map<Object, Long> counted = new HashMap<>(), placed = new HashMap<>(), stats = new HashMap<>();
    private Map<Fluid, Long> fluids;
    private long energy = -1;

    Carried(ServerPlayer player) {
        this.player = player;
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack s = inventory.getItem(i);
            if (!s.isEmpty()) {
                stacks.computeIfAbsent(ForgeRegistries.ITEMS.getKey(s.getItem()), k -> new ArrayList<>()).add(s);
            }
        }
    }

    Set<ResourceLocation> items() {
        return stacks.keySet();
    }

    long count(ItemObjective o) {
        if (o.nbt().isPresent() || o.strictNbt()) {
            return o.item().map(id -> sum(stacks.getOrDefault(id, List.of()), o))
                    .orElseGet(() -> stacks.values().stream().mapToLong(l -> sum(l, o)).sum());
        }
        if (o.item().isPresent()) {
            return counted.computeIfAbsent(o.item().get(), id -> total(stacks.getOrDefault(o.item().get(), List.of())));
        }
        // la clé est l'« Optional » de l'étiquette : jamais égale à l'identifiant d'un objet
        return o.tag().isEmpty() ? 0 : counted.computeIfAbsent(o.tag(), k -> {
            TagKey<Item> tag = TagKey.create(Registries.ITEM, o.tag().get());
            return stacks.values().stream().filter(l -> l.get(0).is(tag)).mapToLong(Carried::total).sum();
        });
    }

    private static long sum(List<ItemStack> stacks, ItemObjective o) {
        return stacks.stream().filter(s -> ItemMatch.matches(o, s)).mapToLong(ItemStack::getCount).sum();
    }

    private static long total(List<ItemStack> stacks) {
        return stacks.stream().mapToLong(ItemStack::getCount).sum();
    }

    long fluid(FluidObjective o) {
        if (fluids == null) {
            fluids = Readings.fluids(player);
        }
        return fluids.entrySet().stream().filter(e -> Readings.matches(e.getKey(), o)).mapToLong(Map.Entry::getValue).sum();
    }

    long energy() {
        if (energy < 0) {
            energy = Readings.energy(player);
        }
        return energy;
    }

    long stat(StatObjective o) {
        return stats.computeIfAbsent(o.stat(), k -> Readings.stat(player, o));
    }

    long placed(PlaceObjective o) {
        return placed.computeIfAbsent(o.block().isPresent() ? o.block().get() : o.blockTag(),
                k -> Readings.placed(player, o));
    }
}
