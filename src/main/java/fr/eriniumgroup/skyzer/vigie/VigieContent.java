package fr.eriniumgroup.skyzer.vigie;

import fr.eriniumgroup.skyzer.core.registry.ModRegistries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.registries.RegistryObject;

/**
 * Registres de la Vigie. <b>Ne toucher à cette classe que si AE2 est chargé</b> : son chargement enregistre le bloc.
 */
public final class VigieContent {

    public static final RegistryObject<Block> STOCK_WATCHER = ModRegistries.BLOCKS.register("stock_watcher", VigieBlock::create);
    public static final RegistryObject<Item> STOCK_WATCHER_ITEM = ModRegistries.ITEMS.register("stock_watcher",
            () -> new BlockItem(STOCK_WATCHER.get(), new Item.Properties()));
    public static final RegistryObject<BlockEntityType<VigieBlockEntity>> STOCK_WATCHER_BE =
            ModRegistries.BLOCK_ENTITIES.register("stock_watcher",
                    () -> BlockEntityType.Builder.of(VigieBlockEntity::new, STOCK_WATCHER.get()).build(null));

    private VigieContent() {}

    /** Force le chargement de la classe (enregistrement). */
    public static void init() {}
}
