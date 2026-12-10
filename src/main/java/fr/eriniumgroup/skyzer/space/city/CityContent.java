package fr.eriniumgroup.skyzer.space.city;

import com.mojang.serialization.Codec;
import fr.eriniumgroup.skyzer.core.registry.ModRegistries;
import fr.eriniumgroup.skyzer.space.city.block.CityLampBlock;
import fr.eriniumgroup.skyzer.space.city.block.CrystalFloraBlock;
import fr.eriniumgroup.skyzer.space.city.block.LightBridgeAnchorBlock;
import fr.eriniumgroup.skyzer.space.city.block.LightBridgeSegmentBlock;
import fr.eriniumgroup.skyzer.space.city.boss.EchoOfRupture;
import fr.eriniumgroup.skyzer.space.city.boss.RuptureAltarBlock;
import fr.eriniumgroup.skyzer.space.city.boss.RuptureAltarBlockEntity;
import fr.eriniumgroup.skyzer.space.city.boss.SanctumDoorBlock;
import fr.eriniumgroup.skyzer.space.city.gen.FrozenCityChunkGenerator;
import fr.eriniumgroup.skyzer.space.city.gen.RadialCityBiomeSource;
import fr.eriniumgroup.skyzer.space.city.mob.CrystalGrazer;
import fr.eriniumgroup.skyzer.space.city.mob.EchoEntity;
import fr.eriniumgroup.skyzer.space.city.mob.EliteSentinel;
import fr.eriniumgroup.skyzer.space.city.mob.FrostWarden;
import fr.eriniumgroup.skyzer.space.city.mob.VoidRay;
import fr.eriniumgroup.skyzer.space.city.quarter.QuarterBeaconBlock;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.GlassBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.registries.RegistryObject;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Blocs, objets, entités, générateur et source de biomes de la Cité Figée. */
public final class CityContent {

    private static final List<RegistryObject<Item>> ITEMS = new ArrayList<>();

    public static final RegistryObject<Block> SKYZER_STONE = block("skyzer_stone", () -> new Block(stone()));
    public static final RegistryObject<Block> POLISHED_SKYZER_STONE =
            block("polished_skyzer_stone", () -> new Block(stone()));
    public static final RegistryObject<Block> SKYZER_BRICKS = block("skyzer_bricks", () -> new Block(stone()));
    public static final RegistryObject<Block> CRACKED_SKYZER_BRICKS =
            block("cracked_skyzer_bricks", () -> new Block(stone()));
    public static final RegistryObject<Block> CHISELED_SKYZER_STONE =
            block("chiseled_skyzer_stone", () -> new Block(stone()));
    public static final RegistryObject<Block> SKYZER_BRICK_STAIRS = block("skyzer_brick_stairs",
            () -> new StairBlock(() -> SKYZER_BRICKS.get().defaultBlockState(), stone()));
    public static final RegistryObject<Block> SKYZER_BRICK_SLAB = block("skyzer_brick_slab", () -> new SlabBlock(stone()));
    public static final RegistryObject<Block> SKYZER_BRICK_WALL =
            block("skyzer_brick_wall", () -> new WallBlock(stone().forceSolidOn()));

    public static final RegistryObject<Block> ETERNAL_FROST = block("eternal_frost", () -> new Block(
            BlockBehaviour.Properties.of().mapColor(MapColor.ICE).strength(3.0f, 6f).friction(0.98f)
                    .sound(SoundType.GLASS).requiresCorrectToolForDrops().lightLevel(s -> 2)));
    public static final RegistryObject<Item> ETERNAL_FROST_SHARD =
            item("eternal_frost_shard", () -> new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final RegistryObject<Block> FUSION_GLASS = block("fusion_glass", () -> new GlassBlock(glass()));
    public static final RegistryObject<Block> FUSION_GLASS_PANE =
            block("fusion_glass_pane", () -> new IronBarsBlock(glass()));

    public static final RegistryObject<Block> CRYSTAL_GRASS = block("crystal_grass", () -> new CrystalFloraBlock(flora()));
    public static final RegistryObject<Block> CRYSTAL_FERN = block("crystal_fern", () -> new CrystalFloraBlock(flora()));
    public static final RegistryObject<Block> FROZEN_BLOOM =
            block("frozen_bloom", () -> new CrystalFloraBlock(flora().lightLevel(s -> 6)));
    public static final RegistryObject<Block> MEMORY_CRYSTAL_CLUSTER = block("memory_crystal_cluster",
            () -> new AmethystClusterBlock(12, 3, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE)
                    .forceSolidOn().noOcclusion().strength(2.0f).requiresCorrectToolForDrops()
                    .sound(SoundType.AMETHYST_CLUSTER).lightLevel(s -> 7).pushReaction(PushReaction.DESTROY)));
    public static final RegistryObject<Item> MEMORY_CRYSTAL =
            item("memory_crystal", () -> new Item(new Item.Properties().rarity(Rarity.RARE)));

    public static final RegistryObject<Block> CITY_LAMP = block("city_lamp", () -> new CityLampBlock(
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_CYAN).strength(2.0f).sound(SoundType.LANTERN)
                    .requiresCorrectToolForDrops()));
    public static final RegistryObject<Block> LIGHT_BRIDGE_SEGMENT = block("light_bridge_segment",
            () -> new LightBridgeSegmentBlock(BlockBehaviour.Properties.copy(Blocks.GLASS).mapColor(MapColor.COLOR_CYAN)));
    public static final RegistryObject<Block> LIGHT_BRIDGE_ANCHOR = block("light_bridge_anchor",
            () -> new LightBridgeAnchorBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK)
                    .sound(SoundType.METAL)));
    public static final RegistryObject<Block> QUARTER_BEACON = block("quarter_beacon",
            () -> new QuarterBeaconBlock(BlockBehaviour.Properties.of().mapColor(MapColor.GOLD).sound(SoundType.METAL)));
    public static final RegistryObject<Block> RUPTURE_ALTAR = block("rupture_altar",
            () -> new RuptureAltarBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).sound(SoundType.METAL)));
    public static final RegistryObject<Block> SANCTUM_DOOR = block("sanctum_door",
            () -> new SanctumDoorBlock(BlockBehaviour.Properties.of().mapColor(MapColor.GOLD).sound(SoundType.METAL)));

    public static final RegistryObject<BlockEntityType<RuptureAltarBlockEntity>> ALTAR_ENTITY =
            ModRegistries.BLOCK_ENTITIES.register("rupture_altar", () -> BlockEntityType.Builder
                    .of(RuptureAltarBlockEntity::new, RUPTURE_ALTAR.get()).build(null));

    public static final RegistryObject<EntityType<EliteSentinel>> ELITE_SENTINEL = entity("elite_sentinel",
            EntityType.Builder.of(EliteSentinel::new, MobCategory.MONSTER).sized(1.2f, 2.8f).clientTrackingRange(8));
    public static final RegistryObject<EntityType<EchoEntity>> ECHO = entity("echo",
            EntityType.Builder.of(EchoEntity::new, MobCategory.MONSTER).sized(0.7f, 1.9f).clientTrackingRange(8));
    public static final RegistryObject<EntityType<VoidRay>> VOID_RAY = entity("void_ray",
            EntityType.Builder.of(VoidRay::new, MobCategory.MONSTER).sized(1.8f, 0.6f).clientTrackingRange(8));
    public static final RegistryObject<EntityType<CrystalGrazer>> CRYSTAL_GRAZER = entity("crystal_grazer",
            EntityType.Builder.of(CrystalGrazer::new, MobCategory.CREATURE).sized(1.0f, 1.1f).clientTrackingRange(10));
    public static final RegistryObject<EntityType<FrostWarden>> FROST_WARDEN = entity("frost_warden",
            EntityType.Builder.of(FrostWarden::new, MobCategory.MISC).sized(1.4f, 3.2f).clientTrackingRange(10)
                    .fireImmune().noSave());
    public static final RegistryObject<EntityType<EchoOfRupture>> ECHO_OF_RUPTURE = entity("echo_of_rupture",
            EntityType.Builder.of(EchoOfRupture::new, MobCategory.MISC).sized(1.8f, 4.5f).clientTrackingRange(10)
                    .fireImmune().noSave());

    static {
        egg("elite_sentinel_spawn_egg", ELITE_SENTINEL, 0x2a3048, 0xa855f7);
        egg("echo_spawn_egg", ECHO, 0x3b2a63, 0x38bdf8);
        egg("void_ray_spawn_egg", VOID_RAY, 0x0b0f1a, 0x38bdf8);
        egg("crystal_grazer_spawn_egg", CRYSTAL_GRAZER, 0x9fc6e8, 0x7f77dd);
    }

    public static final RegistryObject<Codec<? extends ChunkGenerator>> CITY_GENERATOR =
            ModRegistries.CHUNK_GENERATORS.register("frozen_city", () -> FrozenCityChunkGenerator.CODEC);
    public static final RegistryObject<Codec<? extends BiomeSource>> CITY_BIOMES =
            ModRegistries.BIOME_SOURCES.register("city_radial", () -> RadialCityBiomeSource.CODEC);

    private CityContent() {}

    public static void init() {
        // charge la classe : les enregistrements sont dans les champs
    }

    public static List<RegistryObject<Item>> items() {
        return ITEMS;
    }

    private static BlockBehaviour.Properties stone() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(2.0f, 6f).sound(SoundType.DEEPSLATE)
                .requiresCorrectToolForDrops();
    }

    private static BlockBehaviour.Properties glass() {
        return BlockBehaviour.Properties.copy(Blocks.GLASS).mapColor(MapColor.COLOR_PURPLE).lightLevel(s -> 4);
    }

    private static BlockBehaviour.Properties flora() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_BLUE).noCollission().instabreak()
                .sound(SoundType.AMETHYST_CLUSTER).offsetType(BlockBehaviour.OffsetType.XZ)
                .pushReaction(PushReaction.DESTROY);
    }

    private static RegistryObject<Item> item(String name, Supplier<? extends Item> factory) {
        RegistryObject<Item> item = ModRegistries.ITEMS.register(name, factory);
        ITEMS.add(item);
        return item;
    }

    private static RegistryObject<Block> block(String name, Supplier<? extends Block> factory) {
        RegistryObject<Block> block = ModRegistries.BLOCKS.register(name, factory);
        item(name, () -> new BlockItem(block.get(), new Item.Properties()));
        return block;
    }

    private static <T extends net.minecraft.world.entity.Entity> RegistryObject<EntityType<T>> entity(
            String name, EntityType.Builder<T> builder) {
        return ModRegistries.ENTITY_TYPES.register(name, () -> builder.build("skyzer_beyond:" + name));
    }

    private static <T extends Mob> void egg(String name, RegistryObject<EntityType<T>> type, int base, int spots) {
        item(name, () -> new ForgeSpawnEggItem(type, base, spots, new Item.Properties()));
    }
}
