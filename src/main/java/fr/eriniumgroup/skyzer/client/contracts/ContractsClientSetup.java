package fr.eriniumgroup.skyzer.client.contracts;

import fr.eriniumgroup.skyzer.client.profile.AvatarIcons;
import fr.eriniumgroup.skyzer.client.web.WebAvatars;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

/** Branchement client des Contrats. */
public final class ContractsClientSetup {

    private ContractsClientSetup() {}

    public static void init(IEventBus modBus) {
        modBus.addListener((FMLClientSetupEvent e) -> WebAvatars.setProvider(AvatarIcons::png));
    }
}
