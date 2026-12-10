package fr.eriniumgroup.skyzer.dev;

import appeng.api.config.Actionable;
import appeng.api.networking.GridHelper;
import appeng.api.networking.IGridNode;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.storage.MEStorage;
import appeng.blockentity.storage.ChestBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Map;
import java.util.Optional;

/** Réseau AE2 du film (cellule d'énergie créative et ME Chest). Chargée seulement si AE2 est présent. */
final class Ae2Film {

    private Ae2Film() {}

    private static ResourceLocation ae2(String path) {
        return new ResourceLocation("ae2", path);
    }

    static void build(ServerLevel level, BlockPos energy, BlockPos chest) {
        level.setBlockAndUpdate(energy, ForgeRegistries.BLOCKS.getValue(ae2("creative_energy_cell")).defaultBlockState());
        level.setBlockAndUpdate(chest, ForgeRegistries.BLOCKS.getValue(ae2("chest")).defaultBlockState());
        ((ChestBlockEntity) level.getBlockEntity(chest))
                .setCell(new ItemStack(ForgeRegistries.ITEMS.getValue(ae2("item_storage_cell_1k"))));
    }

    /** Le stockage du réseau, une fois le nœud actif. */
    private static Optional<MEStorage> storage(ServerLevel level, BlockPos chest) {
        for (Direction side : Direction.values()) {
            IGridNode node = GridHelper.getExposedNode(level, chest, side);
            if (node != null && node.isActive()) {
                return Optional.of(node.getGrid().getStorageService().getInventory());
            }
        }
        return Optional.empty();
    }

    static boolean insert(ServerLevel level, BlockPos chest, Map<Item, Long> items) {
        Optional<MEStorage> s = storage(level, chest);
        s.ifPresent(inv -> items.forEach(
                (item, n) -> inv.insert(AEItemKey.of(item), n, Actionable.MODULATE, IActionSource.empty())));
        return s.isPresent();
    }

    static boolean extract(ServerLevel level, BlockPos chest, Item item, long count) {
        Optional<MEStorage> s = storage(level, chest);
        s.ifPresent(inv -> inv.extract(AEItemKey.of(item), count, Actionable.MODULATE, IActionSource.empty()));
        return s.isPresent();
    }
}
