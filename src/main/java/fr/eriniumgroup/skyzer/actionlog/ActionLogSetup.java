package fr.eriniumgroup.skyzer.actionlog;

import fr.eriniumgroup.skyzer.actionlog.lookup.LookupCommands;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.IEventBus;

/** Branchement du journal des actions : les écouteurs s'inscrivent seuls, ici les commandes. */
public final class ActionLogSetup {

    private ActionLogSetup() {}

    public static void init(IEventBus modBus) {
        MinecraftForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> LookupCommands.register(e.getDispatcher()));
    }
}
