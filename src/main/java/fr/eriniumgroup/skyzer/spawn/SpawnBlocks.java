package fr.eriniumgroup.skyzer.spawn;

import fr.eriniumgroup.skyzer.core.registry.ModRegistries;
import fr.eriniumgroup.skyzer.spawn.block.ArcheVoyageBlock;
import fr.eriniumgroup.skyzer.spawn.block.ArcheVoyageBlockEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.registries.RegistryObject;

/** Blocs du spawn (staff seulement : posés par les repères du {@code .schem}). */
public final class SpawnBlocks {

    public static final RegistryObject<Block> ARCHE = ModRegistries.BLOCKS.register("arche_voyage", ArcheVoyageBlock::create);
    public static final RegistryObject<Item> ARCHE_ITEM = ModRegistries.ITEMS.register("arche_voyage", () -> new BlockItem(ARCHE.get(), new Item.Properties()));
    public static final RegistryObject<BlockEntityType<ArcheVoyageBlockEntity>> ARCHE_BE = ModRegistries.BLOCK_ENTITIES.register("arche_voyage",
            () -> BlockEntityType.Builder.of(ArcheVoyageBlockEntity::new, ARCHE.get()).build(null));

    public static final RegistryObject<Block> PANTHEON = ModRegistries.BLOCKS.register("pantheon", fr.eriniumgroup.skyzer.spawn.board.PantheonBlock::create);
    public static final RegistryObject<Item> PANTHEON_ITEM = ModRegistries.ITEMS.register("pantheon", () -> new BlockItem(PANTHEON.get(), new Item.Properties()));
    public static final RegistryObject<BlockEntityType<fr.eriniumgroup.skyzer.spawn.board.PantheonBlockEntity>> PANTHEON_BE = ModRegistries.BLOCK_ENTITIES.register("pantheon",
            () -> BlockEntityType.Builder.of(fr.eriniumgroup.skyzer.spawn.board.PantheonBlockEntity::new, PANTHEON.get()).build(null));

    private SpawnBlocks() {}

    /** Force le chargement de la classe (enregistrement). */
    public static void init() {}
}
