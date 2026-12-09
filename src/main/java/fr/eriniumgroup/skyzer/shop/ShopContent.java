package fr.eriniumgroup.skyzer.shop;

import fr.eriniumgroup.skyzer.core.registry.ModRegistries;
import fr.eriniumgroup.skyzer.shop.block.ComptoirBlock;
import fr.eriniumgroup.skyzer.shop.block.ComptoirBlockEntity;
import fr.eriniumgroup.skyzer.shop.block.ComptoirItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.registries.RegistryObject;

/** Registres du Comptoir : bloc, objet, entité de bloc. */
public final class ShopContent {

    public static final RegistryObject<Block> COMPTOIR = ModRegistries.BLOCKS.register("comptoir", ComptoirBlock::create);
    public static final RegistryObject<Item> COMPTOIR_ITEM = ModRegistries.ITEMS.register("comptoir",
            () -> new ComptoirItem(COMPTOIR.get(), new Item.Properties()));
    public static final RegistryObject<BlockEntityType<ComptoirBlockEntity>> COMPTOIR_BE = ModRegistries.BLOCK_ENTITIES.register("comptoir",
            () -> BlockEntityType.Builder.of(ComptoirBlockEntity::new, COMPTOIR.get()).build(null));

    private ShopContent() {}

    /** Force le chargement de la classe (enregistrement). */
    public static void init() {}
}
