package fr.eriniumgroup.skyzer.space.city;

import fr.eriniumgroup.skyzer.contracts.category.ContractCategories;
import fr.eriniumgroup.skyzer.core.registry.ModRegistries;
import fr.eriniumgroup.skyzer.schem.SchemMarkers;
import fr.eriniumgroup.skyzer.space.city.boss.FinalBossLeaderboard;
import fr.eriniumgroup.skyzer.space.city.contract.CityContractCategory;
import fr.eriniumgroup.skyzer.space.city.quarter.Challenges;
import fr.eriniumgroup.skyzer.space.city.quarter.CityFiles;
import fr.eriniumgroup.skyzer.space.city.quarter.QuarterPlacer;
import fr.eriniumgroup.skyzer.spawn.board.Leaderboards;
import fr.eriniumgroup.skyzer.web.WebActionRouter;
import fr.eriniumgroup.skyzer.web.WebScreens;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.SpawnPlacementRegisterEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;

/** Câblage de la Cité Figée (appelé une fois depuis le constructeur du mod). */
public final class CitySetup {

    private CitySetup() {}

    public static void init(IEventBus modBus) {
        CityContent.init();
        CityNetwork.register();
        fr.eriniumgroup.skyzer.space.city.quarter.QuarterRewards.follow();
        declareScreens();
        WebActionRouter.register(Challenges.SCREEN, "answer", Challenges::answer);
        modBus.addListener(CitySetup::attributes);
        modBus.addListener(CitySetup::placements);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == ModRegistries.MAIN_TAB.getKey()) {
                CityContent.items().forEach(o -> e.accept(o.get()));
            }
        });
        modBus.addListener((FMLCommonSetupEvent e) -> e.enqueueWork(() -> {
            // un repère « city_point » n'est lu qu'à la pose du quartier : rien à faire bloc par bloc
            SchemMarkers.register("city_point", (level, pos, rotation, data, random) -> { });
            ContractCategories.register(new CityContractCategory());
            Leaderboards.register("final_boss", new FinalBossLeaderboard(), Leaderboards.ValueFormat.DATE);
            if (ModList.get().isLoaded("ftbchunks")) {
                fr.eriniumgroup.skyzer.compat.ftbchunks.CityClaimGuard.register();
            }
        }));
        MinecraftForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> CityCommands.register(e.getDispatcher()));
        MinecraftForge.EVENT_BUS.addListener((ServerStartedEvent e) -> {
            CityFiles.reload();
            QuarterPlacer.placeAll(e.getServer());
        });
    }

    /** Écran web des énigmes (aussi appelé par les tests, sans bus d'événements). */
    public static void declareScreens() {
        WebScreens.declare("city_riddle", "skyzer_beyond.city.riddle.", "skyzer_beyond.city.quarter.");
    }

    private static void attributes(EntityAttributeCreationEvent e) {
        e.put(CityContent.ELITE_SENTINEL.get(), fr.eriniumgroup.skyzer.space.city.mob.EliteSentinel.attributes().build());
        e.put(CityContent.ECHO.get(), fr.eriniumgroup.skyzer.space.city.mob.EchoEntity.attributes().build());
        e.put(CityContent.VOID_RAY.get(), fr.eriniumgroup.skyzer.space.city.mob.VoidRay.attributes().build());
        e.put(CityContent.CRYSTAL_GRAZER.get(), fr.eriniumgroup.skyzer.space.city.mob.CrystalGrazer.attributes().build());
        e.put(CityContent.FROST_WARDEN.get(), fr.eriniumgroup.skyzer.space.city.mob.FrostWarden.attributes().build());
        e.put(CityContent.ECHO_OF_RUPTURE.get(),
                fr.eriniumgroup.skyzer.space.city.boss.EchoOfRupture.attributes().build());
    }

    private static void placements(SpawnPlacementRegisterEvent e) {
        e.register(CityContent.ELITE_SENTINEL.get(), SpawnPlacements.Type.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (type, level, reason, pos, random) -> City.active() && level.getDifficulty() != Difficulty.PEACEFUL
                        && Mob.checkMobSpawnRules(type, level, reason, pos, random),
                SpawnPlacementRegisterEvent.Operation.REPLACE);
        e.register(CityContent.CRYSTAL_GRAZER.get(), SpawnPlacements.Type.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (type, level, reason, pos, random) -> City.active() && Mob.checkMobSpawnRules(type, level, reason, pos, random),
                SpawnPlacementRegisterEvent.Operation.REPLACE);
    }
}
