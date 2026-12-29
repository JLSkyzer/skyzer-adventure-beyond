package fr.eriniumgroup.skyzer.warehouse;

import fr.eriniumgroup.skyzer.warehouse.panel.PanelHandlers;
import fr.eriniumgroup.skyzer.warehouse.remote.RegistrarHandlers;
import fr.eriniumgroup.skyzer.warehouse.remote.RemoteHandlers;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.core.registry.ModRegistries;
import fr.eriniumgroup.skyzer.warehouse.craft.CouplerHandlers;
import fr.eriniumgroup.skyzer.warehouse.craft.CraftHandlers;
import fr.eriniumgroup.skyzer.warehouse.hub.HubHandlers;
import fr.eriniumgroup.skyzer.warehouse.net.PorterPackets;
import fr.eriniumgroup.skyzer.warehouse.net.PorterTracks;
import fr.eriniumgroup.skyzer.warehouse.port.PortHandlers;
import fr.eriniumgroup.skyzer.warehouse.port.PortMenu;
import fr.eriniumgroup.skyzer.warehouse.rack.Compacting;
import fr.eriniumgroup.skyzer.warehouse.rack.ShelfBlock;
import fr.eriniumgroup.skyzer.warehouse.sort.Families;
import fr.eriniumgroup.skyzer.web.WebScreens;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.TagsUpdatedEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.level.ChunkDataEvent;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.DistExecutor;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/** Branchement de l'Entrepôt (cahier : {@code CAHIER_ENTREPOT.md}). */
public final class WarehouseSetup {

    /** Un clic maintenu ne vide pas un rack en une seconde. */
    private static final int TAKE_DELAY = 5;
    private static final Map<UUID, Long> LAST_TAKE = new HashMap<>();

    /** Une page qui échoue n'arrête ni les autres, ni les robots. */
    private static final Map<String, Consumer<MinecraftServer>> SCREENS = Map.of("hub page", HubHandlers::tick, "port page", PortHandlers::tick,
            "craft page", CraftHandlers::tick, "coupler page", CouplerHandlers::tick, "panel page", PanelHandlers::tick, "remote page", RemoteHandlers::tick);

    private WarehouseSetup() {}

    public static void init(IEventBus modBus) {
        WarehouseContent.init();
        WebScreens.declare("warehouse_hub", "skyzer_beyond.warehouse.");
        PorterPackets.init();
        WebScreens.declare("warehouse_panel", "skyzer_beyond.warehouse.");
        WebScreens.declare("warehouse_port", "skyzer_beyond.warehouse.");
        WebScreens.declare("warehouse_craft", "skyzer_beyond.warehouse.");
        WebScreens.declare("warehouse_automation", "skyzer_beyond.warehouse.");
        WebScreens.declare("warehouse_output", "skyzer_beyond.warehouse.");
        WebScreens.declare("warehouse_coupler", "skyzer_beyond.warehouse.");
        WebScreens.declare("warehouse_registrar", "skyzer_beyond.warehouse.");
        WebScreens.declare("warehouse_remote", "skyzer_beyond.warehouse.");
        RegistrarHandlers.register();
        RemoteHandlers.register();
        CraftHandlers.register();
        CouplerHandlers.register();
        HubHandlers.register();
        PortHandlers.register();
        PanelHandlers.register();
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == ModRegistries.MAIN_TAB.getKey()) {
                WarehouseContent.all().forEach(e::accept);
            }
        });
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> fr.eriniumgroup.skyzer.client.warehouse.WarehouseClient.init(modBus));

        MinecraftForge.EVENT_BUS.addListener((TickEvent.ServerTickEvent e) -> {
            if (e.phase != TickEvent.Phase.END || !WarehouseConfig.enabled()) {
                return;
            }
            WarehouseService service = WarehouseService.get(e.getServer());
            service.tick();
            SCREENS.forEach((name, tick) -> service.isolated(name, () -> tick.accept(e.getServer())));
        });
        MinecraftForge.EVENT_BUS.addListener((BlockEvent.NeighborNotifyEvent e) -> {
            if (e.getLevel() instanceof ServerLevel sl) {
                WarehouseService.get(sl.getServer()).neighbourhood(sl, e.getPos());
            }
        });
        MinecraftForge.EVENT_BUS.addListener((ChunkEvent.Load e) -> {
            if (e.getLevel() instanceof ServerLevel sl && e.getChunk() instanceof LevelChunk c) {
                WarehouseService.get(sl.getServer()).chunkLoaded(sl, c.getPos().toLong());
            }
        });
        MinecraftForge.EVENT_BUS.addListener((ChunkDataEvent.Save e) -> {
            if (e.getLevel() instanceof ServerLevel sl && e.getChunk() instanceof LevelChunk c) {
                WarehouseService.get(sl.getServer()).chunkSaved(c);
            }
        });
        MinecraftForge.EVENT_BUS.addListener((TagsUpdatedEvent e) -> {
            if (e.getUpdateCause() == TagsUpdatedEvent.UpdateCause.SERVER_DATA_LOAD) {
                Compacting.forget();
                Families.forget();
                WarehouseService.recipesChanged();
            }
        });
        MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.AddReloadListenerEvent e) -> e.addListener(new fr.eriniumgroup.skyzer.warehouse.craft.smart.Machines()));
        MinecraftForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> {
            WarehouseService.stopped();
            PorterTracks.clear();
            HubHandlers.clear();
            PortHandlers.clear();
            CraftHandlers.clear();
            CouplerHandlers.clear();
            PanelHandlers.clear();
            fr.eriniumgroup.skyzer.warehouse.screen.WallScreens.clear();
            RemoteHandlers.clear();
            LAST_TAKE.clear();
        });
        MinecraftForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent e) -> {
            if (e.getEntity() instanceof net.minecraft.server.level.ServerPlayer p) {
                WarehouseService.get(p.server).arrived(p);
            }
        });
        MinecraftForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> {
            PorterTracks.forget(e.getEntity().getUUID());
            HubHandlers.forget(e.getEntity().getUUID());
            PortHandlers.forget(e.getEntity().getUUID());
            CraftHandlers.forget(e.getEntity().getUUID());
            CouplerHandlers.forget(e.getEntity().getUUID());
            PanelHandlers.forget(e.getEntity().getUUID());
            RemoteHandlers.forget(e.getEntity().getUUID());
            LAST_TAKE.remove(e.getEntity().getUUID());
        });
        MinecraftForge.EVENT_BUS.addListener(WarehouseSetup::onLeftClick);
        // un Porteur passe sous des plafonds bas : son passager n'y étouffe pas
        MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.entity.living.LivingAttackEvent e) -> {
            if (e.getEntity().getVehicle() instanceof fr.eriniumgroup.skyzer.warehouse.porter.SeatEntity && e.getSource().is(net.minecraft.world.damagesource.DamageTypes.IN_WALL)) {
                e.setCanceled(true);
            }
        });
    }

    /** Clic gauche sur une case remplie : prendre une pile au lieu de casser le rack. Accroupi, on casse. */
    private static void onLeftClick(PlayerInteractEvent.LeftClickBlock e) {
        var p = e.getEntity();
        if (!(e.getLevel().getBlockState(e.getPos()).getBlock() instanceof ShelfBlock shelf) || !shelf.picks(p, e.getPos())) {
            return;
        }
        int slot = ShelfBlock.aimedSlot(p, e.getPos());
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        long now = e.getLevel().getGameTime();
        if (p instanceof ServerPlayer sp && e.getAction() == PlayerInteractEvent.LeftClickBlock.Action.START
                && now - LAST_TAKE.getOrDefault(sp.getUUID(), -100L) >= TAKE_DELAY) {
            LAST_TAKE.put(sp.getUUID(), now);
            ShelfBlock.takeByHand(sp, e.getPos(), slot);
        }
    }
}
