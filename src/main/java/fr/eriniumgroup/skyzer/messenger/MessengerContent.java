package fr.eriniumgroup.skyzer.messenger;

import fr.eriniumgroup.skyzer.core.registry.ModRegistries;
import fr.eriniumgroup.skyzer.messenger.terminal.OrderTerminalBlock;
import fr.eriniumgroup.skyzer.messenger.terminal.OrderTerminalBlockEntity;
import fr.eriniumgroup.skyzer.messenger.terminal.ShippingTerminalBlock;
import fr.eriniumgroup.skyzer.messenger.terminal.ShippingTerminalBlockEntity;
import fr.eriniumgroup.skyzer.messenger.terminal.TerminalMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.registries.RegistryObject;

/** Registres des Messagers : terminal de commande, terminal d'expédition, leurs entités et leur menu hybride. */
public final class MessengerContent {

    public static final RegistryObject<Block> ORDER_TERMINAL = ModRegistries.BLOCKS.register("terminal_commande", OrderTerminalBlock::create);
    public static final RegistryObject<Item> ORDER_TERMINAL_ITEM = ModRegistries.ITEMS.register("terminal_commande",
            () -> new BlockItem(ORDER_TERMINAL.get(), new Item.Properties()));
    public static final RegistryObject<BlockEntityType<OrderTerminalBlockEntity>> ORDER_TERMINAL_BE = ModRegistries.BLOCK_ENTITIES.register(
            "terminal_commande", () -> BlockEntityType.Builder.of(OrderTerminalBlockEntity::new, ORDER_TERMINAL.get()).build(null));

    public static final RegistryObject<Block> SHIPPING_TERMINAL = ModRegistries.BLOCKS.register("shipping_terminal", ShippingTerminalBlock::create);
    public static final RegistryObject<Item> SHIPPING_TERMINAL_ITEM = ModRegistries.ITEMS.register("shipping_terminal",
            () -> new BlockItem(SHIPPING_TERMINAL.get(), new Item.Properties()));
    public static final RegistryObject<BlockEntityType<ShippingTerminalBlockEntity>> SHIPPING_TERMINAL_BE = ModRegistries.BLOCK_ENTITIES.register(
            "shipping_terminal", () -> BlockEntityType.Builder.of(ShippingTerminalBlockEntity::new, SHIPPING_TERMINAL.get()).build(null));

    /** Menu des deux terminaux. Nature et tampon viennent de l'ouverture : position, expédition, tampon visible. */
    public static final RegistryObject<MenuType<TerminalMenu>> TERMINAL_MENU = ModRegistries.MENUS.register("terminal",
            () -> IForgeMenuType.create((id, inv, buf) -> new TerminalMenu(id, inv, buf.readBlockPos(), buf.readBoolean(), buf.readBoolean(), null)));

    private MessengerContent() {}

    /** Force le chargement de la classe (enregistrement). */
    /** Hélices du Messager, en boucle tant qu'il passe à portée d'oreille (fabriqué par {@code tools/son/entrepot.py}). */
    public static final RegistryObject<net.minecraft.sounds.SoundEvent> HOVER = ModRegistries.SOUNDS.register("messenger.hover",
            () -> net.minecraft.sounds.SoundEvent.createVariableRangeEvent(fr.eriniumgroup.skyzer.SkyzerBeyond.id("messenger.hover")));

    public static void init() {}
}
