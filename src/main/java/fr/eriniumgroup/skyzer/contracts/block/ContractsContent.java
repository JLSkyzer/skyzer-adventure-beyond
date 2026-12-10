package fr.eriniumgroup.skyzer.contracts.block;

import fr.eriniumgroup.skyzer.core.registry.ModRegistries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.registries.RegistryObject;

/** Tableau des Contrats et Plaques d'Ordre. */
public final class ContractsContent {

    public static final RegistryObject<Block> TABLEAU_CONTRATS = ModRegistries.BLOCKS.register("tableau_contrats",
            ContractBoardBlock::create);
    public static final RegistryObject<Block> PLAQUE_ORDRE = ModRegistries.BLOCKS.register("plaque_ordre",
            OrderPlaqueBlock::create);
    public static final RegistryObject<Item> TABLEAU_CONTRATS_ITEM = ModRegistries.ITEMS.register("tableau_contrats",
            () -> new BlockItem(TABLEAU_CONTRATS.get(), new Item.Properties()));
    public static final RegistryObject<Item> PLAQUE_ORDRE_ITEM = ModRegistries.ITEMS.register("plaque_ordre",
            () -> new BlockItem(PLAQUE_ORDRE.get(), new Item.Properties()));

    public static final RegistryObject<BlockEntityType<ContractBlockEntity>> BLOCK_ENTITY =
            ModRegistries.BLOCK_ENTITIES.register("contracts_board", () -> BlockEntityType.Builder
                    .of(ContractBlockEntity::new, TABLEAU_CONTRATS.get(), PLAQUE_ORDRE.get()).build(null));

    private ContractsContent() {}

    /** Force le chargement de la classe (enregistrement). */
    public static void init() {}
}
