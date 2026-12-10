package fr.eriniumgroup.skyzer.exchange;

import fr.eriniumgroup.skyzer.core.registry.ModRegistries;
import fr.eriniumgroup.skyzer.exchange.stall.StallBlock;
import fr.eriniumgroup.skyzer.exchange.stall.StallBlockEntity;
import fr.eriniumgroup.skyzer.exchange.stall.StallBlockItem;
import fr.eriniumgroup.skyzer.exchange.trade.TradeMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.registries.RegistryObject;

/** Registres des échanges : l'Étal et le menu du trade. */
public final class ExchangeContent {

    public static final RegistryObject<Block> STALL = ModRegistries.BLOCKS.register("stall", StallBlock::create);
    public static final RegistryObject<Item> STALL_ITEM = ModRegistries.ITEMS.register("stall",
            () -> new StallBlockItem(STALL.get(), new Item.Properties()));
    public static final RegistryObject<BlockEntityType<StallBlockEntity>> STALL_BE = ModRegistries.BLOCK_ENTITIES.register(
            "stall", () -> BlockEntityType.Builder.of(StallBlockEntity::new, STALL.get()).build(null));
    public static final RegistryObject<MenuType<TradeMenu>> TRADE_MENU = ModRegistries.MENUS.register("trade",
            () -> IForgeMenuType.create((id, inv, buf) -> new TradeMenu(id, inv)));

    private ExchangeContent() {}

    /** Force le chargement de la classe (enregistrement). */
    public static void init() {}
}
