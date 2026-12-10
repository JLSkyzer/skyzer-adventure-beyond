package fr.eriniumgroup.skyzer.messenger.auto;

import fr.eriniumgroup.skyzer.core.registry.ModRegistries;
import fr.eriniumgroup.skyzer.messenger.MessengerService;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.registries.RegistryObject;
import net.minecraftforge.server.ServerLifecycleHooks;

/** Registres des terminaux automatiques. */
public final class AutoContent {

    public static final RegistryObject<Block> ORDER_TERMINAL = ModRegistries.BLOCKS.register("auto_order_terminal",
            () -> AutoTerminalBlock.create(AutoOrderTerminalBlockEntity::new));
    public static final RegistryObject<Item> ORDER_TERMINAL_ITEM = ModRegistries.ITEMS.register("auto_order_terminal",
            () -> new BlockItem(ORDER_TERMINAL.get(), new Item.Properties()));
    public static final RegistryObject<BlockEntityType<AutoOrderTerminalBlockEntity>> ORDER_BE = ModRegistries.BLOCK_ENTITIES
            .register("auto_order_terminal",
                    () -> BlockEntityType.Builder.of(AutoOrderTerminalBlockEntity::new, ORDER_TERMINAL.get()).build(null));

    public static final RegistryObject<Block> SHIPPING_TERMINAL = ModRegistries.BLOCKS.register("auto_shipping_terminal",
            () -> AutoTerminalBlock.create(AutoShippingTerminalBlockEntity::new));
    public static final RegistryObject<Item> SHIPPING_TERMINAL_ITEM = ModRegistries.ITEMS.register("auto_shipping_terminal",
            () -> new BlockItem(SHIPPING_TERMINAL.get(), new Item.Properties()));
    public static final RegistryObject<BlockEntityType<AutoShippingTerminalBlockEntity>> SHIPPING_BE = ModRegistries.BLOCK_ENTITIES
            .register("auto_shipping_terminal",
                    () -> BlockEntityType.Builder.of(AutoShippingTerminalBlockEntity::new, SHIPPING_TERMINAL.get()).build(null));

    /** Menu des deux terminaux automatiques : position, expédition ou achat. */
    public static final RegistryObject<MenuType<AutoTerminalMenu>> MENU = ModRegistries.MENUS.register("auto_terminal",
            () -> IForgeMenuType.create(
                    (id, inv, buf) -> new AutoTerminalMenu(id, inv, buf.readBlockPos(), buf.readBoolean(), null, null)));

    private static boolean listening;

    private AutoContent() {}

    /** Enregistrement, et suivi des ventes arrivées pour l'écran des terminaux d'expédition. */
    public static void init() {
        if (listening) {
            return;
        }
        listening = true;
        AutoTerminalHandlers.register();
        MessengerService.addArrivalListener((terminalId, owner, result, now) -> {
            var server = ServerLifecycleHooks.getCurrentServer();
            if (server == null) {
                return;
            }
            MessengerService.get(server).terminal(terminalId).ifPresent(t -> {
                ServerLevel l = server.getLevel(t.pos().dimension());
                if (l != null && l.isLoaded(t.pos().pos())
                        && l.getBlockEntity(t.pos().pos()) instanceof AutoShippingTerminalBlockEntity be) {
                    be.onSale(result);
                }
            });
        });
    }
}
