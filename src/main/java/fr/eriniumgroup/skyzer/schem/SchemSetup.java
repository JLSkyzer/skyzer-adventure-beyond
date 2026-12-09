package fr.eriniumgroup.skyzer.schem;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.IEventBus;

/** Branchement du système {@code .schem}. */
public final class SchemSetup {

    private SchemSetup() {}

    public static void init(IEventBus modBus) {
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
