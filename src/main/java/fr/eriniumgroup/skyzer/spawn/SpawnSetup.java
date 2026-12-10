package fr.eriniumgroup.skyzer.spawn;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;

/** Branchement du spawn. */
public final class SpawnSetup {

    private SpawnSetup() {}

    public static void init(IEventBus modBus) {
        SpawnBlocks.init();
        fr.eriniumgroup.skyzer.spawn.tavern.TavernMusic.init();
        MinecraftForge.EVENT_BUS.register(fr.eriniumgroup.skyzer.spawn.tavern.TavernMusic.class);
        fr.eriniumgroup.skyzer.spawn.board.PantheonScreen.declare();
        fr.eriniumgroup.skyzer.spawn.welcome.WelcomeScreen.declare();
        fr.eriniumgroup.skyzer.spawn.tavern.RumorScreen.declare();
        fr.eriniumgroup.skyzer.spawn.tavern.TavernScreen.declare();
        fr.eriniumgroup.skyzer.spawn.tavern.RumorSources.register(new fr.eriniumgroup.skyzer.spawn.tavern.NextEventRumor());
        fr.eriniumgroup.skyzer.spawn.tavern.RumorSources.register(new fr.eriniumgroup.skyzer.spawn.tavern.LoreRumors());
        MinecraftForge.EVENT_BUS.register(fr.eriniumgroup.skyzer.spawn.event.PylonInfo.class);
        MinecraftForge.EVENT_BUS.register(fr.eriniumgroup.skyzer.spawn.welcome.WelcomeEvents.class);
        MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.RegisterCommandsEvent e) -> fr.eriniumgroup.skyzer.spawn.event.EventCommands.register(e.getDispatcher()));
        MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.server.ServerStartingEvent e) -> {
            if (fr.eriniumgroup.skyzer.spawn.tavern.TavernConfig.DEMO_EVENT.get()
                    && fr.eriniumgroup.skyzer.spawn.event.WorldEventRegistry.get(fr.eriniumgroup.skyzer.spawn.event.DemoEvent.ID).isEmpty()) {
                fr.eriniumgroup.skyzer.spawn.event.WorldEventRegistry.register(new fr.eriniumgroup.skyzer.spawn.event.DemoEvent());
            }
        });
        fr.eriniumgroup.skyzer.spawn.board.Leaderboards.register("fortune", (server, n) -> fr.eriniumgroup.skyzer.economy.FortuneRanking.top(server, n).stream()
                .map(e -> new fr.eriniumgroup.skyzer.spawn.board.LeaderboardEntry(e.uuid(), e.name(), e.cents())).toList(),
                fr.eriniumgroup.skyzer.spawn.board.Leaderboards.ValueFormat.MONEY);
        fr.eriniumgroup.skyzer.spawn.entity.SpawnEntities.init(modBus);
        MinecraftForge.EVENT_BUS.register(SpawnBootstrap.class);
        MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.RegisterCommandsEvent e) -> SpawnCommands.register(e.getDispatcher()));
        MinecraftForge.EVENT_BUS.register(fr.eriniumgroup.skyzer.protection.zone.ZoneEvents.class);
        MinecraftForge.EVENT_BUS.register(fr.eriniumgroup.skyzer.protection.zone.ZoneRepel.class);
        modBus.addListener((net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent e) -> e.enqueueWork(() -> {
            if (net.minecraftforge.fml.ModList.get().isLoaded("ftbchunks")) {
                fr.eriniumgroup.skyzer.compat.ftbchunks.FtbChunksZoneGuard.register();
            }
        }));
    }
}
