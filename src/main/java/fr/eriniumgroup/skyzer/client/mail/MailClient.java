package fr.eriniumgroup.skyzer.client.mail;

import fr.eriniumgroup.skyzer.mail.relay.PostalContent;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

/** Branchement client du Relais postal. */
public final class MailClient {

    private MailClient() {}

    public static void init(IEventBus modBus) {
        modBus.addListener((FMLClientSetupEvent e) -> e.enqueueWork(
                () -> MenuScreens.register(PostalContent.MAIL_MENU.get(), MailScreen::new)));
    }
}
