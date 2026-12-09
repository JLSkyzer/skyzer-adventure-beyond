package fr.eriniumgroup.skyzer.spawn;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;

/** Branchement du spawn. */
public final class SpawnSetup {

    private SpawnSetup() {}

    public static void init(IEventBus modBus) {
        SpawnBlocks.init();
        fr.eriniumgroup.skyzer.spawn.board.PantheonScreen.declare();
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
