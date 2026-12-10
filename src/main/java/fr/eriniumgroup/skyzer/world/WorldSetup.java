package fr.eriniumgroup.skyzer.world;

import fr.eriniumgroup.skyzer.core.config.DataDir;
import fr.eriniumgroup.skyzer.core.registry.ModRegistries;
import fr.eriniumgroup.skyzer.spawn.tavern.RumorSources;
import fr.eriniumgroup.skyzer.world.block.SapGeodeFeature;
import fr.eriniumgroup.skyzer.world.ruin.RuinCommands;
import fr.eriniumgroup.skyzer.world.ruin.RuinContent;
import fr.eriniumgroup.skyzer.world.ruin.RuinEvents;
import fr.eriniumgroup.skyzer.world.ruin.RuinMarkers;
import fr.eriniumgroup.skyzer.world.ruin.RuinRumorSource;
import fr.eriniumgroup.skyzer.world.sentinel.SentinelEntities;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.crafting.CraftingHelper;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.server.ServerAboutToStartEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;

/** Branchement du contenu de monde (M13). */
public final class WorldSetup {

    /** Quête installée seulement quand la Sève existe dans le monde. */
    public static final String SAP_QUEST = "chronicles/chapters/prologue/quests/prologue_seve.json";

    private WorldSetup() {}

    public static void init(IEventBus modBus) {
        SkyzerMaterials.register();
        RuinContent.init();
        SentinelEntities.init(modBus);
        ModRegistries.FEATURES.register("sap_geode", SapGeodeFeature::new);
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, WorldFlags.SPEC, "skyzer_beyond-world.toml");

        modBus.addListener((FMLCommonSetupEvent e) -> e.enqueueWork(() -> {
            CraftingHelper.register(WorldContentCondition.SERIALIZER);
            RuinMarkers.register();
            RumorSources.register(new RuinRumorSource());
        }));
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == ModRegistries.MAIN_TAB.getKey()) {
                SkyzerMaterials.shown().forEach(o -> e.accept(o.get()));
                e.accept(RuinContent.SAP_DOOR_ITEM.get());
                e.accept(RuinContent.SAP_SOCKET_ITEM.get());
                SentinelEntities.eggs().forEach(o -> e.accept(o.get()));
            }
        });
        MinecraftForge.EVENT_BUS.register(RuinEvents.class);
        MinecraftForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> RuinCommands.register(e.getDispatcher()));
        // avant la lecture des Chroniques (au démarrage du serveur)
        MinecraftForge.EVENT_BUS.addListener((ServerAboutToStartEvent e) -> {
            if (WorldFlags.enabled(WorldFlags.SAP_GEODES)) {
                DataDir.installDefault(SAP_QUEST);
            }
        });
    }
}
