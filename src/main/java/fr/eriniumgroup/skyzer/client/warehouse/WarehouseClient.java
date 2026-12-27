package fr.eriniumgroup.skyzer.client.warehouse;

import fr.eriniumgroup.skyzer.client.web.HybridWebScreen;
import fr.eriniumgroup.skyzer.warehouse.WarehouseContent;
import fr.eriniumgroup.skyzer.warehouse.hub.HubMenu;
import fr.eriniumgroup.skyzer.warehouse.net.PorterPackets;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

/** Branchement client de l'Entrepôt : écran du Hub, façades des racks, robots, message d'état sous le viseur. */
public final class WarehouseClient {

    private WarehouseClient() {}

    /** Hub : cases réelles, le reste est la page {@code warehouse_hub}. */
    private static final class HubScreen extends HybridWebScreen<HubMenu> {
        HubScreen(HubMenu menu, Inventory inv, Component title) {
            super(menu, inv, title);
        }
    }

    public static void init(IEventBus modBus) {
        modBus.addListener((FMLClientSetupEvent e) -> e.enqueueWork(() -> MenuScreens.register(WarehouseContent.HUB_MENU.get(), HubScreen::new)));
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e) -> e.registerBlockEntityRenderer(WarehouseContent.RACK_BE.get(), c -> new RackRenderer()));
        modBus.addListener((RegisterGuiOverlaysEvent e) -> e.registerAboveAll("warehouse_status", StatusOverlay::render));
        PorterPackets.setClientSink(m -> Minecraft.getInstance().execute(() -> ClientPorters.apply(m)));
        MinecraftForge.EVENT_BUS.addListener(PorterRenderer::onRender);
        MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent e) -> {
            var level = Minecraft.getInstance().level;
            if (e.phase == TickEvent.Phase.END && level != null && !Minecraft.getInstance().isPaused()) {
                ClientPorters.tick(level);
            }
        });
        MinecraftForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> ClientPorters.clear());
    }
}
