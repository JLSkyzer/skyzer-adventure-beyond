package fr.eriniumgroup.skyzer.client.messenger;

import fr.eriniumgroup.skyzer.messenger.MessengerContent;
import fr.eriniumgroup.skyzer.messenger.net.MessengerNet;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

/** Branchement client des Messagers : écran des terminaux, trajectoires reçues, rendu du Messager en vol. */
public final class MessengerClient {

    private MessengerClient() {}

    public static void init(IEventBus modBus) {
        modBus.addListener((FMLClientSetupEvent e) -> e.enqueueWork(() -> {
            MenuScreens.register(MessengerContent.TERMINAL_MENU.get(), TerminalScreen::new);
            MenuScreens.register(fr.eriniumgroup.skyzer.messenger.auto.AutoContent.MENU.get(), AutoTerminalScreen::new);
        }));
        modBus.addListener((EntityRenderersEvent.RegisterLayerDefinitions e) ->
                e.registerLayerDefinition(MessengerModel.LAYER, MessengerModel::createLayer));
        MessengerNet.setClientSink(m -> net.minecraft.client.Minecraft.getInstance().execute(() -> ClientFlights.apply(m)));
        MinecraftForge.EVENT_BUS.addListener(MessengerRenderer::onRender);
        MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent e) -> {
            if (e.phase == TickEvent.Phase.END) {
                var level = net.minecraft.client.Minecraft.getInstance().level;
                if (level != null) {
                    ClientFlights.tick(level);
                }
            }
        });
        MinecraftForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> {
            ClientFlights.clear();
            MessengerRenderer.invalidate();
        });
    }
}
