package fr.eriniumgroup.skyzer.client.web;

import fr.eriniumgroup.skyzer.web.WebSetup;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

/** Branchement client du socle web : récepteur des paquets (les réglages et la touche viennent à la tâche 7 bis). */
public final class ClientWebSetup {

    private ClientWebSetup() {}

    public static void init(IEventBus modBus) {
        modBus.addListener((FMLClientSetupEvent e) -> e.enqueueWork(() -> WebSetup.setClientSink(new ClientWebPackets())));
    }
}
