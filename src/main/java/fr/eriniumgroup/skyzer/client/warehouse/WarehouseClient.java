package fr.eriniumgroup.skyzer.client.warehouse;

import fr.eriniumgroup.skyzer.client.toast.SkyzerToast;
import fr.eriniumgroup.skyzer.client.web.HybridWebScreen;
import fr.eriniumgroup.skyzer.warehouse.WarehouseClientConfig;
import fr.eriniumgroup.skyzer.warehouse.WarehouseContent;
import fr.eriniumgroup.skyzer.warehouse.hub.HubMenu;
import fr.eriniumgroup.skyzer.warehouse.craft.AutomationMenu;
import fr.eriniumgroup.skyzer.warehouse.craft.OutputMenu;
import fr.eriniumgroup.skyzer.warehouse.craft.RecipeCardItem;
import fr.eriniumgroup.skyzer.warehouse.craft.StationMenu;
import fr.eriniumgroup.skyzer.warehouse.port.PortMenu;
import net.minecraftforge.client.event.EntityRenderersEvent;
import fr.eriniumgroup.skyzer.warehouse.net.C2SRide;
import fr.eriniumgroup.skyzer.warehouse.net.PorterPackets;
import fr.eriniumgroup.skyzer.warehouse.porter.SeatEntity;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraftforge.client.event.InputEvent;
import fr.eriniumgroup.skyzer.warehouse.net.S2CAlert;
import fr.eriniumgroup.skyzer.warehouse.rack.ShelfBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.rack.ShelfItem;
import fr.eriniumgroup.skyzer.warehouse.remote.ChipItem;
import fr.eriniumgroup.skyzer.warehouse.remote.RemoteMenu;
import fr.eriniumgroup.skyzer.warehouse.remote.TabletItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.MenuScreens;
import java.util.List;
import net.minecraft.world.level.block.Block;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.world.entity.player.Inventory;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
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

    /** Importeur et Exporteur, même principe. */
    private static final class PortScreen extends HybridWebScreen<PortMenu> {
        PortScreen(PortMenu menu, Inventory inv, Component title) {
            super(menu, inv, title);
        }

        @Override
        public void onPageMessage(String action, com.google.gson.JsonObject payload) {
            if (action.equals("search")) {
                fr.eriniumgroup.skyzer.client.exchange.ItemSearchScreen.join("item", payload);
            }
            super.onPageMessage(action, payload);
        }
    }

    private static final class StationScreen extends HybridWebScreen<StationMenu> {
        StationScreen(StationMenu menu, Inventory inv, Component title) {
            super(menu, inv, title);
        }
    }

    private static final class AutomationScreen extends HybridWebScreen<AutomationMenu> {
        AutomationScreen(AutomationMenu menu, Inventory inv, Component title) {
            super(menu, inv, title);
        }

        @Override
        public void onPageMessage(String action, com.google.gson.JsonObject payload) {
            if (action.equals("recipes")) { // rien pour le serveur : les recettes de cette machine, dans JEI
                if (net.minecraftforge.fml.ModList.get().isLoaded("jei") && payload.get("id") instanceof com.google.gson.JsonPrimitive id) {
                    fr.eriniumgroup.skyzer.client.compat.jei.MachineRecipes.open(id.getAsString(), payload.get("show") instanceof com.google.gson.JsonPrimitive show ? show.getAsString() : "");
                }
                return;
            }
            if (action.equals("search")) {
                fr.eriniumgroup.skyzer.client.exchange.ItemSearchScreen.join("item", payload);
            }
            super.onPageMessage(action, payload);
        }
    }

    private static final class OutputScreen extends HybridWebScreen<OutputMenu> {
        OutputScreen(OutputMenu menu, Inventory inv, Component title) {
            super(menu, inv, title);
        }
    }

    private static final class RemoteScreen extends HybridWebScreen<RemoteMenu> {
        RemoteScreen(RemoteMenu menu, Inventory inv, Component title) {
            super(menu, inv, title);
        }
    }

    public static void init(IEventBus modBus) {
        modBus.addListener((FMLClientSetupEvent e) -> e.enqueueWork(() -> {
            MenuScreens.register(WarehouseContent.HUB_MENU.get(), HubScreen::new);
            fr.eriniumgroup.skyzer.client.web.WebScreenRegistry.register("warehouse_panel", fr.eriniumgroup.skyzer.client.exchange.ItemSearchScreen::new);
            MenuScreens.register(WarehouseContent.PORT_MENU.get(), PortScreen::new);
            MenuScreens.register(WarehouseContent.STATION_MENU.get(), StationScreen::new);
            MenuScreens.register(WarehouseContent.AUTOMATION_MENU.get(), AutomationScreen::new);
            MenuScreens.register(WarehouseContent.OUTPUT_MENU.get(), OutputScreen::new);
            MenuScreens.register(WarehouseContent.REMOTE_MENU.get(), RemoteScreen::new);
            ItemProperties.register(WarehouseContent.RECIPE_CARD.get(), SkyzerBeyond.id("written"), (stack, level, who, seed) -> RecipeCardItem.read(stack) == null ? 0 : 1);
            for (Block b : List.of(WarehouseContent.LOCKER.get(), WarehouseContent.COMPACTOR.get(), WarehouseContent.TANK.get())) {
                ItemProperties.register(b.asItem(), SkyzerBeyond.id("tier"), (stack, level, who, seed) -> ShelfItem.tier(stack).ordinal());
            }
        }));
        modBus.addListener((RegisterClientReloadListenersEvent e) -> e.registerReloadListener((ResourceManagerReloadListener) m -> {
            RackMeshes.reload();
            WallMeshes.reload();
        }));
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e) -> e.registerBlockEntityRenderer(WarehouseContent.CRAFT_STATION_BE.get(), CraftStationRenderer::new));
        modBus.addListener((net.minecraftforge.client.event.RegisterColorHandlersEvent.Item e) -> {
            e.register((s, layer) -> layer == 1 ? ChipItem.tint(s) : -1, WarehouseContent.CHIP.get());
            e.register((s, layer) -> layer == 1 ? ChipItem.tint(TabletItem.chip(s)) : -1, WarehouseContent.TABLET.get());
            e.register(DropModel::tint, WarehouseContent.DROP.get());
        });
        modBus.addListener(FacadeModel::wrap);
        modBus.addListener(DropModel::wrap);
        modBus.addListener(FacadeModel::tint);
        modBus.addListener((RegisterKeyMappingsEvent e) -> e.register(BuildView.KEY));
        modBus.addListener((RegisterGuiOverlaysEvent e) -> e.registerAboveAll("warehouse_build", BuildView::legend));
        ShelfBlockEntity.setView(RackMeshes::touch);
        modBus.addListener((RegisterGuiOverlaysEvent e) -> e.registerAboveAll("warehouse_status", StatusOverlay::render));
        PorterPackets.setClientSink(m -> Minecraft.getInstance().execute(() -> ClientPorters.apply(m)));
        PorterPackets.setAlertSink(m -> Minecraft.getInstance().execute(() -> alert(m)));
        PorterPackets.setGlowSink(m -> Minecraft.getInstance().execute(() -> RackGlow.show(m.blocks())));
        MinecraftForge.EVENT_BUS.addListener(PorterRenderer::onRender);
        MinecraftForge.EVENT_BUS.addListener(RackGlow::onRender);
        PorterPackets.setWallSink(m -> Minecraft.getInstance().execute(() -> WallMeshes.apply(m)));
        MinecraftForge.EVENT_BUS.addListener(RackMeshes::onRender);
        MinecraftForge.EVENT_BUS.addListener(WallMeshes::onRender);
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e) -> e.registerEntityRenderer(WarehouseContent.SEAT.get(), NoopRenderer::new));
        // le siège vit un tick en avance : le jeu dessine entre sa place d'avant et sa place d'après, comme pour le robot
        SeatEntity.setView(id -> {
            var level = Minecraft.getInstance().level;
            var track = ClientPorters.tracks().get(id);
            return level == null || track == null ? null : track.motion().at(ClientPorters.now(level, 2));
        });
        MinecraftForge.EVENT_BUS.addListener((InputEvent.InteractionKeyMappingTriggered e) -> {
            var player = Minecraft.getInstance().player;
            if (!e.isUseItem() || e.getHand() != InteractionHand.MAIN_HAND || player == null || player.isPassenger() || player.isSecondaryUseActive()
                    || player.getMainHandItem().getItem() instanceof BlockItem) {
                return; // un bloc en main, on construit
            }
            var porter = ClientPorters.aimed(Minecraft.getInstance());
            if (porter != null) {
                e.setCanceled(true);
                e.setSwingHand(true);
                PorterPackets.CHANNEL.sendToServer(new C2SRide(porter));
            }
        });
        MinecraftForge.EVENT_BUS.addListener(BuildView::onRender);
        MinecraftForge.EVENT_BUS.addListener(WarehouseVolumes::onInit);
        MinecraftForge.EVENT_BUS.addListener(WarehouseVolumes::onClose);
        MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent e) -> {
            var level = Minecraft.getInstance().level;
            if (e.phase == TickEvent.Phase.END && level != null && !Minecraft.getInstance().isPaused()) {
                ClientPorters.tick(level);
                BuildView.tick(Minecraft.getInstance());
            }
        });
        MinecraftForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> {
            ClientPorters.clear();
            RackGlow.clear();
            RackMeshes.clear();
            WallMeshes.clear();
            BuildView.clear();
        });
    }

    private static void alert(S2CAlert m) {
        SkyzerToast.Kind kind = m.ready() ? SkyzerToast.Kind.WAREHOUSE : SkyzerToast.Kind.WAREHOUSE_BLOCKED;
        if (WarehouseClientConfig.MESSAGES.get()) {
            SkyzerToast.show(kind, m.title(), m.text(), m.icon());
        } else {
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(kind.sound(), 1F, 1F));
        }
    }
}
