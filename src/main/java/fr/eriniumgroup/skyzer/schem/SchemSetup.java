package fr.eriniumgroup.skyzer.schem;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.IEventBus;

/** Branchement du système {@code .schem}. */
public final class SchemSetup {

    private SchemSetup() {}

    public static void init(IEventBus modBus) {
        SchemContent.init();
        MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.RegisterCommandsEvent e) -> SchemCommands.register(e.getDispatcher()));
        MinecraftForge.EVENT_BUS.register(StructureStates.class);
        MinecraftForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> {
            MissingBlocks.shared().clear();
            SchemPlacer.clear();
        });
        MinecraftForge.EVENT_BUS.addListener((TickEvent.ServerTickEvent e) -> {
            if (e.phase == TickEvent.Phase.END) {
                SchemPlacer.tick();
            }
        });
    }
}
