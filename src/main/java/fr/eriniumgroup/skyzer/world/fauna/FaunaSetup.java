package fr.eriniumgroup.skyzer.world.fauna;

import fr.eriniumgroup.skyzer.core.config.DataDir;
import fr.eriniumgroup.skyzer.core.registry.ModRegistries;
import fr.eriniumgroup.skyzer.world.WorldFlags;
import fr.eriniumgroup.skyzer.world.companion.Gleaner;
import fr.eriniumgroup.skyzer.world.fauna.census.FaunaCommands;
import fr.eriniumgroup.skyzer.world.miniboss.MiniBossCommands;
import fr.eriniumgroup.skyzer.world.miniboss.MiniBossContent;
import fr.eriniumgroup.skyzer.world.miniboss.MiniBossDirector;
import fr.eriniumgroup.skyzer.world.miniboss.MiniBossEntity;
import fr.eriniumgroup.skyzer.world.miniboss.RuinRestorationTracker;
import fr.eriniumgroup.skyzer.world.mount.MountConfig;
import fr.eriniumgroup.skyzer.world.mount.SkyGlider;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.ComposterBlock;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.SpawnPlacementRegisterEvent;
import net.minecraftforge.event.server.ServerAboutToStartEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;

/** Branchement de la faune, de la monture, du compagnon et des mini-boss (M14). Coupé par défaut ({@link WorldFlags}). */
public final class FaunaSetup {

    /** Collection de Codex installée seulement quand les mini-boss peuvent paraître. */
    public static final String ECHOES = "codex/echos_errants.json";

    private FaunaSetup() {}

    public static void init(IEventBus modBus) {
        MiniBossContent.init();
        FaunaContent.BIOME_MODIFIERS.register(modBus);
        modBus.addListener(FaunaSetup::attributes);
        modBus.addListener(FaunaSetup::placements);
        modBus.addListener((FMLCommonSetupEvent e) -> e.enqueueWork(() ->
                ComposterBlock.COMPOSTABLES.put(FaunaContent.SEVE_MOSS.get(), 0.65F)));
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == ModRegistries.MAIN_TAB.getKey()) {
                FaunaContent.items().forEach(o -> e.accept(o.get()));
            }
        });
        MinecraftForge.EVENT_BUS.register(MiniBossDirector.class);
        MinecraftForge.EVENT_BUS.register(RuinRestorationTracker.class);
        MinecraftForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> {
            FaunaCommands.register(e.getDispatcher());
            MiniBossCommands.register(e.getDispatcher());
        });
        MinecraftForge.EVENT_BUS.addListener((ServerAboutToStartEvent e) -> {
            if (WorldFlags.enabled(WorldFlags.FAUNA)) {
                DataDir.installDefault(ECHOES);
            }
        });
    }

    private static void attributes(EntityAttributeCreationEvent e) {
        e.put(FaunaContent.SAP_GRAZER.get(), SapGrazer.attributes().build());
        e.put(FaunaContent.BRASS_BEETLE.get(), BrassBeetle.attributes().build());
        e.put(FaunaContent.STAR_MOTH.get(), StarMoth.attributes().build());
        e.put(FaunaContent.RUPTURE_WRAITH.get(), RuptureWraith.attributes().build());
        e.put(FaunaContent.CRYSTAL_PROWLER.get(), CrystalProwler.attributes().build());
        e.put(FaunaContent.COG_MITE.get(), CogMite.attributes().build());
        e.put(FaunaContent.SKY_GLIDER.get(), SkyGlider.attributes().build());
        e.put(FaunaContent.GLEANER.get(), Gleaner.attributes().build());
        e.put(MiniBossContent.BRAMBLE.get(), MiniBossEntity.attributes(120, 9, 6, 0.23).build());
        e.put(MiniBossContent.AUTOMATON.get(), MiniBossEntity.attributes(160, 11, 12, 0.22).build());
        e.put(MiniBossContent.HERALD.get(), MiniBossEntity.attributes(140, 10, 8, 0.25).build());
    }

    /** Une créature n'apparaît que si la faune est activée et sa configuration le permet. */
    public static boolean allowed(String id, RandomSource random) {
        return WorldFlags.enabled(WorldFlags.FAUNA) && FaunaConfig.allows(id, random.nextDouble());
    }

    private static boolean companions() {
        return WorldFlags.enabled(WorldFlags.FAUNA) && FaunaConfig.read(MountConfig.ENABLED, false);
    }

    public static boolean moth(EntityType<StarMoth> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos,
                               RandomSource random) {
        return allowed("star_moth", random) && FaunaSpawnRules.isNightTime(level.dayTime()) && level.canSeeSky(pos);
    }

    private static <T extends Animal> SpawnPlacements.SpawnPredicate<T> animal(String id) {
        return (type, level, reason, pos, random) -> allowed(id, random)
                && Animal.checkAnimalSpawnRules(type, level, reason, pos, random);
    }

    private static <T extends Animal> SpawnPlacements.SpawnPredicate<T> companion() {
        return (type, level, reason, pos, random) -> companions()
                && Animal.checkAnimalSpawnRules(type, level, reason, pos, random);
    }

    private static void placements(SpawnPlacementRegisterEvent e) {
        place(e, FaunaContent.SAP_GRAZER.get(), animal("sap_grazer"));
        place(e, FaunaContent.BRASS_BEETLE.get(), animal("brass_beetle"));
        place(e, FaunaContent.STAR_MOTH.get(), FaunaSetup::moth);
        place(e, FaunaContent.RUPTURE_WRAITH.get(), (type, level, reason, pos, random) ->
                allowed("rupture_wraith", random) && RuptureWraith.canSpawn(type, level, reason, pos, random));
        place(e, FaunaContent.CRYSTAL_PROWLER.get(), (type, level, reason, pos, random) ->
                allowed("crystal_prowler", random) && CrystalProwler.canSpawn(type, level, reason, pos, random));
        place(e, FaunaContent.COG_MITE.get(), (type, level, reason, pos, random) ->
                allowed("cog_mite", random) && CogMite.canSpawn(type, level, reason, pos, random));
        place(e, FaunaContent.SKY_GLIDER.get(), companion());
        place(e, FaunaContent.GLEANER.get(), companion());
    }

    private static <T extends net.minecraft.world.entity.Entity> void place(SpawnPlacementRegisterEvent e,
                                                                            EntityType<T> type,
                                                                            SpawnPlacements.SpawnPredicate<T> rule) {
        e.register(type, SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, rule,
                SpawnPlacementRegisterEvent.Operation.AND);
    }
}
