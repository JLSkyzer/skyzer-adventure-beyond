package fr.eriniumgroup.skyzer.client.web;

import fr.eriniumgroup.skyzer.client.web.settings.ClientSettings;
import fr.eriniumgroup.skyzer.client.web.settings.SettingsScreen;
import fr.eriniumgroup.skyzer.web.WebClientConfig;
import fr.eriniumgroup.skyzer.web.WebSetup;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

/** Branchement client du socle web : récepteur des paquets, réglages, bouton « Config » de la liste des mods. */
public final class ClientWebSetup {

    private ClientWebSetup() {}

    public static void init(IEventBus modBus) {
        CrestImages.init();
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.TickEvent.ClientTickEvent e) -> {
            if (e.phase == net.minecraftforge.event.TickEvent.Phase.END) {
                WebCovered.tick();
                WebHandover.tick();
            }
        });
        ModLoadingContext.get().registerExtensionPoint(ConfigScreenHandler.ConfigScreenFactory.class,
                () -> new ConfigScreenHandler.ConfigScreenFactory((mc, parent) -> new SettingsScreen(parent)));
        modBus.addListener((FMLClientSetupEvent e) -> e.enqueueWork(() -> {
            net.minecraft.client.gui.screens.MenuScreens.register(fr.eriniumgroup.skyzer.economy.EconomyContent.BORNE_MENU.get(),
                    fr.eriniumgroup.skyzer.client.economy.BorneScreen::new);
            net.minecraft.client.gui.screens.MenuScreens.register(fr.eriniumgroup.skyzer.essentials.EssentialsContent.TRASH_MENU.get(),
                    fr.eriniumgroup.skyzer.client.essentials.TrashScreen::new);
            net.minecraft.client.gui.screens.MenuScreens.register(fr.eriniumgroup.skyzer.essentials.EssentialsContent.INVSEE_MENU.get(),
                    fr.eriniumgroup.skyzer.client.essentials.InvseeScreen::new);
            net.minecraft.client.gui.screens.MenuScreens.register(fr.eriniumgroup.skyzer.web.demo.WebTestMenu.TYPE.get(),
                    fr.eriniumgroup.skyzer.client.web.demo.WebTestHybridScreen::new);
            fr.eriniumgroup.skyzer.client.sceau.ClientLoginHandler.init();
            fr.eriniumgroup.skyzer.client.sceau.ClientSceau.init();
            WebSetup.setClientSink(new ClientWebPackets());
            ClientSettings.register("web.scale", WebClientConfig.SCALE, 0.5, WebPageHost.MAX_SCALE, 0.05, "skyzer_beyond.web.settings.option.scale");
        }));
    }
}
