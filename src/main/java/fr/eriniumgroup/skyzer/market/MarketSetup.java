package fr.eriniumgroup.skyzer.market;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.shop.ShopService;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.IEventBus;

/** Branchement du marché vivant sur le Comptoir : prix de rachat, tendance, relevés, {@code /skz market}. */
public final class MarketSetup {

    private MarketSetup() {}

    public static void init(IEventBus modBus) {
        MinecraftForge.EVENT_BUS.addListener((RegisterCommandsEvent e) ->
                MarketCommands.register(e.getDispatcher(), e.getBuildContext()));
        MinecraftForge.EVENT_BUS.addListener((ServerStartedEvent e) -> {
            // Les GameTests des autres systèmes attendent le prix fixe du catalogue : ceux du marché l'installent eux-mêmes.
            if (MarketConfig.enabled() && !(e.getServer() instanceof GameTestServer)) {
                install(e.getServer());
            }
        });
        MinecraftForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> uninstall());
        MinecraftForge.EVENT_BUS.addListener((TickEvent.ServerTickEvent e) -> {
            if (e.phase != TickEvent.Phase.END || !MarketConfig.enabled()
                    || e.getServer().getTickCount() % MarketConfig.snapshotIntervalTicks() != 0) {
                return;
            }
            try {
                LivingMarket.get(e.getServer()).snapshotPass(e.getServer().overworld().getGameTime());
            } catch (RuntimeException ex) {
                SkyzerBeyond.LOGGER.error("[skyzer_beyond] relevé du marché en échec", ex);
            }
        });
    }

    /** Le Comptoir demande désormais ses prix de rachat et ses tendances au marché de ce monde. */
    public static void install(MinecraftServer server) {
        LivingMarket m = LivingMarket.get(server);
        ShopService.setBuybackPricer(m);
        ShopService.setTrendProvider(m);
    }

    /** Retour au prix fixe. */
    public static void uninstall() {
        ShopService.setBuybackPricer(null);
        ShopService.setTrendProvider(null);
    }
}
