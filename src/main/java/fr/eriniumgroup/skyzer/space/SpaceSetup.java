package fr.eriniumgroup.skyzer.space;

import fr.eriniumgroup.skyzer.core.registry.ModRegistries;
import fr.eriniumgroup.skyzer.mixin.FloatingAccessor;
import fr.eriniumgroup.skyzer.space.equipment.EquipmentSync;
import fr.eriniumgroup.skyzer.space.equipment.SpaceEquipment;
import fr.eriniumgroup.skyzer.space.equipment.SpaceEquipmentMenu;
import fr.eriniumgroup.skyzer.space.moon.fauna.CraterSkimmer;
import fr.eriniumgroup.skyzer.space.moon.fauna.MoonSpawnRules;
import fr.eriniumgroup.skyzer.space.moon.fauna.RegolithGrazer;
import fr.eriniumgroup.skyzer.space.moon.fauna.UmbralStalker;
import fr.eriniumgroup.skyzer.web.WebScreens;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.capabilities.RegisterCapabilitiesEvent;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.SpawnPlacementRegisterEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.IEventBus;

/** Branchement de l'espace (M16). Actif par défaut ({@code space.enabled} de {@code skyzer_beyond-world.toml}). */
public final class SpaceSetup {

    private SpaceSetup() {}

    public static void init(IEventBus modBus) {
        SpaceContent.init();
        SpaceNetwork.register();
        declareScreens();
        SpaceEquipmentMenu.registerActions();
        modBus.addListener((RegisterCapabilitiesEvent e) -> e.register(SpaceEquipment.class));
        modBus.addListener(SpaceSetup::attributes);
        modBus.addListener(SpaceSetup::placements);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == ModRegistries.MAIN_TAB.getKey()) {
                SpaceContent.items().forEach(o -> e.accept(o.get()));
            }
        });
        MinecraftForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p) {
                SpaceNetwork.REGISTRAR.send(p, new SpaceNetwork.S2CState(Space.active(p.level())));
                EquipmentSync.sendFull(p);
            }
        });
        MinecraftForge.EVENT_BUS.addListener((PlayerEvent.PlayerRespawnEvent e) -> resync(e.getEntity()));
        MinecraftForge.EVENT_BUS.addListener((PlayerEvent.PlayerChangedDimensionEvent e) -> resync(e.getEntity()));
        MinecraftForge.EVENT_BUS.addListener((PlayerEvent.StartTracking e) -> {
            if (e.getTarget() instanceof ServerPlayer target && e.getEntity() instanceof ServerPlayer viewer) {
                EquipmentSync.sendVisible(target, viewer);
            }
        });
    }

    /** Écran web de l'Équipement (aussi appelé par les tests, sans bus d'événements). */
    public static void declareScreens() {
        WebScreens.declare("space_equipment", "skyzer_beyond.space.equipment.");
    }

    /** Le mouvement d'un module n'est pas un vol triché : le serveur ne doit pas expulser le joueur. */
    public static void allowFloating(ServerPlayer p) {
        if (p.connection != null) {
            ((FloatingAccessor) p.connection).skyzer$setAboveGroundTickCount(0);
        }
    }

    private static void resync(net.minecraft.world.entity.player.Player player) {
        if (player instanceof ServerPlayer p) {
            EquipmentSync.sendFull(p);
            EquipmentSync.sendVisibleToTracking(p);
        }
    }

    private static void attributes(EntityAttributeCreationEvent e) {
        e.put(SpaceContent.REGOLITH_GRAZER.get(), RegolithGrazer.attributes().build());
        e.put(SpaceContent.CRATER_SKIMMER.get(), CraterSkimmer.attributes().build());
        e.put(SpaceContent.UMBRAL_STALKER.get(), UmbralStalker.attributes().build());
    }

    private static void placements(SpawnPlacementRegisterEvent e) {
        e.register(SpaceContent.REGOLITH_GRAZER.get(), SpawnPlacements.Type.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, MoonSpawnRules::grazer, SpawnPlacementRegisterEvent.Operation.REPLACE);
        e.register(SpaceContent.CRATER_SKIMMER.get(), SpawnPlacements.Type.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, MoonSpawnRules::skimmer, SpawnPlacementRegisterEvent.Operation.REPLACE);
        e.register(SpaceContent.UMBRAL_STALKER.get(), SpawnPlacements.Type.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, MoonSpawnRules::stalker, SpawnPlacementRegisterEvent.Operation.REPLACE);
    }
}
