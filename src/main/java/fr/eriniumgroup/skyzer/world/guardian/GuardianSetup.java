package fr.eriniumgroup.skyzer.world.guardian;

import fr.eriniumgroup.skyzer.codex.ResonanceCompass;
import fr.eriniumgroup.skyzer.core.registry.ModRegistries;
import fr.eriniumgroup.skyzer.schem.SchemMarkers;
import fr.eriniumgroup.skyzer.spawn.tavern.RumorSources;
import fr.eriniumgroup.skyzer.world.guardian.arena.ArenaCoreMarker;
import fr.eriniumgroup.skyzer.world.guardian.arena.ArenaGuard;
import fr.eriniumgroup.skyzer.world.guardian.arena.ArenaRegistry;
import fr.eriniumgroup.skyzer.world.guardian.compass.GuardianResonanceLocator;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;

/** Branchement des Gardiens de la Rupture (M15). */
public final class GuardianSetup {

    private GuardianSetup() {}

    public static void init(IEventBus modBus) {
        GuardianContent.init();
        modBus.addListener((EntityAttributeCreationEvent e) -> {
            e.put(GuardianContent.SEVE.get(), attributes(300, 8, 6, 0.25));
            e.put(GuardianContent.ENGRENAGE.get(), attributes(500, 12, 12, 0.22));
            e.put(GuardianContent.ETOILES.get(), attributes(800, 16, 16, 0.28));
        });
        modBus.addListener((FMLCommonSetupEvent e) -> e.enqueueWork(() -> {
            // registre global : la génération du monde ne consulte que lui
            SchemMarkers.register("arena_core", new ArenaCoreMarker());
            ResonanceCompass.setLocator(new GuardianResonanceLocator());
            GuardianBoards.register();
            RumorSources.register(new GuardianRumors());
        }));
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == ModRegistries.MAIN_TAB.getKey()) {
                GuardianContent.items().forEach(e::accept);
            }
        });
        MinecraftForge.EVENT_BUS.register(GuardianFightHooks.class);
        // les arènes sont gardées dès le premier tick, avant même qu'un joueur n'en approche une
        MinecraftForge.EVENT_BUS.addListener((ServerStartedEvent e) -> ArenaRegistry.get(e.getServer()));
        MinecraftForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> ArenaGuard.clear());
        MinecraftForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> GuardianCommands.register(e.getDispatcher()));
    }

    private static AttributeSupplier attributes(double health, double damage, double armor, double speed) {
        return GuardianEntity.attributes(health, damage, armor, speed).build();
    }
}
