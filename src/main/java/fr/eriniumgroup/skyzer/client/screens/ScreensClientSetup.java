package fr.eriniumgroup.skyzer.client.screens;

import fr.eriniumgroup.skyzer.client.screens.debug.ClientDebugSummary;
import fr.eriniumgroup.skyzer.client.screens.debug.SkyzerDebugHud;
import fr.eriniumgroup.skyzer.client.screens.loading.EarlyBridge;
import fr.eriniumgroup.skyzer.client.screens.loading.FmlTomlRepair;
import fr.eriniumgroup.skyzer.client.screens.pause.PauseEvents;
import fr.eriniumgroup.skyzer.client.screens.inventory.InventoryRail;
import fr.eriniumgroup.skyzer.client.screens.skin.InventorySkin;
import fr.eriniumgroup.skyzer.client.screens.skin.MenuSkin;
import fr.eriniumgroup.skyzer.client.toast.AlertLog;
import fr.eriniumgroup.skyzer.client.toast.PageNotes;
import fr.eriniumgroup.skyzer.screens.inventory.InventoryStatusNet;
import fr.eriniumgroup.skyzer.screens.tab.TabStatusNet;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import fr.eriniumgroup.skyzer.client.screens.tab.PlayerListHud;
import fr.eriniumgroup.skyzer.client.screens.title.TitleEvents;
import fr.eriniumgroup.skyzer.client.web.settings.ClientSettings;
import fr.eriniumgroup.skyzer.screens.ScreensClientConfig;
import fr.eriniumgroup.skyzer.screens.debug.DebugSummaryNet;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.CustomizeGuiOverlayEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.fml.loading.FMLPaths;

/** Branchement client des écrans hors jeu. */
public final class ScreensClientSetup {

    private ScreensClientSetup() {}

    public static void init(IEventBus modBus) {
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOW, false, ScreenEvent.Opening.class,
                TitleEvents::onOpening);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOW, false, ScreenEvent.Opening.class,
                PauseEvents::onOpening);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, ScreenEvent.Render.Pre.class, MenuSkin::begin);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, ScreenEvent.Render.Post.class, MenuSkin::end);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, ScreenEvent.Render.Pre.class, InventorySkin::begin);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, ScreenEvent.Render.Post.class, InventorySkin::end);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, ScreenEvent.Init.Post.class, InventoryRail::onInit);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, ScreenEvent.RenderInventoryMobEffects.class,
                InventoryRail::onEffects);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, ClientPlayerNetworkEvent.LoggingOut.class,
                e -> {
                    InventoryRail.forget();
                    PlayerListHud.forget();
                    AlertLog.forget();
                    PageNotes.forget();
                });
        modBus.addListener((RegisterClientReloadListenersEvent e) -> e.registerReloadListener(InventorySkin.reloader()));
        MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, RenderGuiOverlayEvent.Pre.class,
                PlayerListHud::onOverlay);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, InputEvent.MouseScrollingEvent.class, PlayerListHud::onScroll);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, ClientChatReceivedEvent.class, PageNotes::onMessage);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, TickEvent.ClientTickEvent.class, PageNotes::onTick);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOW, false, ScreenEvent.Render.Post.class, PageNotes::onRender);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, CustomizeGuiOverlayEvent.DebugText.class,
                SkyzerDebugHud::onDebugText);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, TickEvent.ClientTickEvent.class,
                ClientDebugSummary::tick);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, ClientPlayerNetworkEvent.LoggingOut.class,
                ClientDebugSummary::logout);
        // en jeu, la scène du chargement n'a plus d'usage
        MinecraftForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, ClientPlayerNetworkEvent.LoggingIn.class,
                e -> EarlyBridge.release());
        modBus.addListener((FMLClientSetupEvent e) -> e.enqueueWork(() -> {
            DebugSummaryNet.setClientSink(ClientDebugSummary::receive);
            InventoryStatusNet.setClientSink(InventoryRail::receive);
            TabStatusNet.setClientSink(PlayerListHud::receive);
            ClientSettings.register("screens.loading_animations", ScreensClientConfig.LOADING_ANIMATIONS,
                    "skyzer_beyond.web.settings.option.loading_animations");
            ClientSettings.register("screens.f3_cards", ScreensClientConfig.F3_CARDS,
                    "skyzer_beyond.web.settings.option.f3_cards");
            ClientSettings.register("screens.messenger_arrivals", ScreensClientConfig.MESSENGER_ARRIVALS,
                    "skyzer_beyond.web.settings.option.messenger_arrivals");
            ClientSettings.register("screens.followed_quest", ScreensClientConfig.FOLLOWED_QUEST,
                    "skyzer_beyond.web.settings.option.followed_quest");
            ClientSettings.register("screens.toasts", ScreensClientConfig.TOASTS,
                    "skyzer_beyond.web.settings.option.toasts");
            ClientSettings.register("screens.toast_sounds", ScreensClientConfig.TOAST_SOUNDS,
                    "skyzer_beyond.web.settings.option.toast_sounds");
            ClientSettings.register("screens.page_notes", ScreensClientConfig.PAGE_NOTES,
                    "skyzer_beyond.web.settings.option.page_notes");
            ClientSettings.register("screens.damage_signal", ScreensClientConfig.DAMAGE_SIGNAL,
                    "skyzer_beyond.web.settings.option.damage_signal");
            ClientSettings.register("screens.page_animations", ScreensClientConfig.PAGE_ANIMATIONS,
                    "skyzer_beyond.web.settings.option.page_animations");
            FmlTomlRepair.checkAndRepair(FMLPaths.GAMEDIR.get());
        }));
    }
}
