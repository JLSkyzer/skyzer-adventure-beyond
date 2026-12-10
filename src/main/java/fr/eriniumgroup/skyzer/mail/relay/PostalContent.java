package fr.eriniumgroup.skyzer.mail.relay;

import fr.eriniumgroup.skyzer.core.registry.ModRegistries;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.registries.RegistryObject;

/** Registres du Relais postal. */
public final class PostalContent {

    public static final RegistryObject<Block> RELAIS_POSTAL =
            ModRegistries.BLOCKS.register("relais_postal", RelaisPostalBlock::create);
    public static final RegistryObject<Item> RELAIS_POSTAL_ITEM = ModRegistries.ITEMS.register("relais_postal",
            () -> new BlockItem(RELAIS_POSTAL.get(), new Item.Properties()));
    public static final RegistryObject<BlockEntityType<RelaisPostalBlockEntity>> RELAIS_POSTAL_BE =
            ModRegistries.BLOCK_ENTITIES.register("relais_postal", () -> BlockEntityType.Builder
                    .of(RelaisPostalBlockEntity::new, RELAIS_POSTAL.get()).build(null));
    public static final RegistryObject<MenuType<MailMenu>> MAIL_MENU = ModRegistries.MENUS.register("mail",
            () -> IForgeMenuType.create((id, inv, buf) -> new MailMenu(id, inv)));

    private PostalContent() {}

    /** Force le chargement de la classe (enregistrement). */
    public static void init() {}
}
