package fr.eriniumgroup.skyzer.client.messenger;

import fr.eriniumgroup.skyzer.messenger.MessengerContent;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

/** Branchement client des Messagers : écran des terminaux. */
public final class MessengerClient {

    private MessengerClient() {}

    public static void init(IEventBus modBus) {
        modBus.addListener((FMLClientSetupEvent e) -> e.enqueueWork(
                () -> MenuScreens.register(MessengerContent.TERMINAL_MENU.get(), TerminalScreen::new)));
    }
}
