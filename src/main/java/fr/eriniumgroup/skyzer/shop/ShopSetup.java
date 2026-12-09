package fr.eriniumgroup.skyzer.shop;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.web.WebScreens;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.IEventBus;

/** Branchement du Comptoir : permissions, écrans, chargement du catalogue au démarrage. */
public final class ShopSetup {

    private ShopSetup() {}

    public static void init(IEventBus modBus) {
        ShopContent.init();
        ShopPermissions.init();
        declareScreens();
        fr.eriniumgroup.skyzer.shop.web.ShopEditorHandlers.register();
        fr.eriniumgroup.skyzer.shop.web.ComptoirHandlers.register();
        MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.RegisterCommandsEvent e) ->
                fr.eriniumgroup.skyzer.shop.command.ShopCommands.register(e.getDispatcher()));
        net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT,
                () -> () -> fr.eriniumgroup.skyzer.client.shop.ShopClient.init(modBus));
        MinecraftForge.EVENT_BUS.addListener((ServerStartedEvent e) -> {
            if (ShopConfig.enabled()) {
                // Les exemples sont déjà copiés par DataDir.installDefaults (M0a).
                int n = ShopService.get(e.getServer()).reload().catalog().articles().size();
                SkyzerBeyond.LOGGER.info("[skyzer_beyond] Comptoir : {} article(s) chargé(s)", n);
            }
        });
    }

    /** Écrans web du Comptoir (aussi appelé par les tests, sans bus d'événements). */
    public static void declareScreens() {
        WebScreens.declare("comptoir", "skyzer_beyond.shop.ui.");
        WebScreens.declare("shop_editor", "skyzer_beyond.shop.editor.");
    }
}
