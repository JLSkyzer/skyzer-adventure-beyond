package fr.eriniumgroup.skyzer.space;

import com.mojang.serialization.Codec;
import earth.terrarium.adastra.common.entities.vehicles.Rocket;
import fr.eriniumgroup.skyzer.core.registry.ModRegistries;
import fr.eriniumgroup.skyzer.space.equipment.ModuleKind;
import fr.eriniumgroup.skyzer.space.equipment.OxygenTankItem;
import fr.eriniumgroup.skyzer.space.equipment.PropulsorModuleItem;
import fr.eriniumgroup.skyzer.space.equipment.SpaceEquipmentMenu;
import fr.eriniumgroup.skyzer.space.equipment.SpaceModuleItem;
import fr.eriniumgroup.skyzer.space.event.FusioniteMeteor;
import fr.eriniumgroup.skyzer.space.moon.LunarChunkGenerator;
import fr.eriniumgroup.skyzer.space.moon.MessengerWreckBlock;
import fr.eriniumgroup.skyzer.space.moon.fauna.CraterSkimmer;
import fr.eriniumgroup.skyzer.space.moon.fauna.RegolithGrazer;
import fr.eriniumgroup.skyzer.space.moon.fauna.UmbralStalker;
import fr.eriniumgroup.skyzer.space.rocket.SkyzerRocket;
import fr.eriniumgroup.skyzer.space.rocket.SkyzerRocketItem;
import fr.eriniumgroup.skyzer.space.suit.FusionSuitItem;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.SandBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.registries.RegistryObject;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Objets, blocs, entités, menu et générateur de l'espace. */
public final class SpaceContent {

    private static final List<RegistryObject<Item>> ITEMS = new ArrayList<>();

    public static final RegistryObject<Item> OXYGEN_MASK = item("oxygen_mask", () -> new Item(single()));
    public static final RegistryObject<Item> OXYGEN_HARNESS = item("oxygen_harness", () -> new Item(single()));
    public static final RegistryObject<Item> OXYGEN_TANK = item("oxygen_tank", () -> new OxygenTankItem(single()));
    public static final RegistryObject<Item> PARACHUTE_MODULE =
            item("parachute_module", () -> new SpaceModuleItem(ModuleKind.PARACHUTE, new Item.Properties()));
    public static final RegistryObject<Item> PROPULSOR_MODULE =
            item("propulsor_module", () -> new PropulsorModuleItem(new Item.Properties()));
    public static final RegistryObject<Item> THERMAL_MODULE =
            item("thermal_padding_module", () -> new SpaceModuleItem(ModuleKind.THERMAL, new Item.Properties()));

    public static final RegistryObject<Item> FUSION_HELMET = suit("fusion_suit_helmet", ArmorItem.Type.HELMET);
    public static final RegistryObject<Item> FUSION_CHEST = suit("fusion_suit_chest", ArmorItem.Type.CHESTPLATE);
    public static final RegistryObject<Item> FUSION_LEGS = suit("fusion_suit_legs", ArmorItem.Type.LEGGINGS);
    public static final RegistryObject<Item> FUSION_BOOTS = suit("fusion_suit_boots", ArmorItem.Type.BOOTS);

    public static final RegistryObject<EntityType<Rocket>> TIER_5_ROCKET = entity("tier_5_rocket",
            EntityType.Builder.<Rocket>of(SkyzerRocket::create, MobCategory.MISC).sized(1.1f, 7.0f).fireImmune()
                    .clientTrackingRange(10));
    public static final RegistryObject<Item> TIER_5_ROCKET_ITEM = item("tier_5_rocket", SkyzerRocketItem::new);

    public static final RegistryObject<Block> LUNAR_REGOLITH = block("lunar_regolith", () -> new SandBlock(0x8e98a8,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_GRAY).strength(0.5f).sound(SoundType.SAND)) {
        @Override
        public void tick(net.minecraft.world.level.block.state.BlockState state, net.minecraft.server.level.ServerLevel level,
                         net.minecraft.core.BlockPos pos, net.minecraft.util.RandomSource random) {
            // le régolithe tient en place : le générateur le pose par millions
        }
    });
    public static final RegistryObject<Block> LUNAR_STONE = block("lunar_stone", () -> new Block(stone(1.5f, 6f)));
    public static final RegistryObject<Block> LUNAR_DEEPSTONE = block("lunar_deepstone", () -> new Block(stone(3f, 6f)));
    public static final RegistryObject<Block> LUNAR_FUSIONITE_ORE = block("lunar_fusionite_ore",
            () -> new DropExperienceBlock(stone(4.5f, 6f).lightLevel(s -> 3), UniformInt.of(3, 7)));
    public static final RegistryObject<Block> FUSIONITE_METEORITE = block("fusionite_meteorite",
            () -> new Block(stone(5f, 6f).lightLevel(s -> 3)));
    public static final RegistryObject<Block> MESSENGER_WRECK = block("messenger_wreck",
            () -> new MessengerWreckBlock(stone(3f, 6f).sound(SoundType.COPPER).noOcclusion()));
    public static final RegistryObject<Block> MESSENGER_WRECK_DEBRIS = block("messenger_wreck_debris",
            () -> new Block(stone(2f, 6f).sound(SoundType.COPPER).noOcclusion()));

    public static final RegistryObject<Item> REGOLITH_FLEECE = item("regolith_fleece", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> SKIMMER_MEMBRANE = item("skimmer_membrane", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> UMBRAL_ESSENCE =
            item("umbral_essence", () -> new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));

    public static final RegistryObject<EntityType<RegolithGrazer>> REGOLITH_GRAZER = entity("regolith_grazer",
            EntityType.Builder.of(RegolithGrazer::new, MobCategory.CREATURE).sized(0.9f, 1.0f).clientTrackingRange(10));
    public static final RegistryObject<EntityType<CraterSkimmer>> CRATER_SKIMMER = entity("crater_skimmer",
            EntityType.Builder.of(CraterSkimmer::new, MobCategory.CREATURE).sized(0.7f, 0.7f).clientTrackingRange(8));
    public static final RegistryObject<EntityType<UmbralStalker>> UMBRAL_STALKER = entity("umbral_stalker",
            EntityType.Builder.of(UmbralStalker::new, MobCategory.MONSTER).sized(0.7f, 2.0f).clientTrackingRange(8));
    public static final RegistryObject<EntityType<FusioniteMeteor>> METEOR = entity("fusionite_meteor",
            EntityType.Builder.<FusioniteMeteor>of(FusioniteMeteor::new, MobCategory.MISC).sized(1f, 1f)
                    .clientTrackingRange(10).updateInterval(2).noSave().noSummon());

    static {
        egg("regolith_grazer_spawn_egg", REGOLITH_GRAZER, 0x8e98a8, 0x3ee6c4);
        egg("crater_skimmer_spawn_egg", CRATER_SKIMMER, 0x5f6878, 0xff7a45);
        egg("umbral_stalker_spawn_egg", UMBRAL_STALKER, 0x14121f, 0x8a6bff);
    }

    public static final RegistryObject<MenuType<SpaceEquipmentMenu>> EQUIPMENT_MENU = ModRegistries.MENUS.register(
            "space_equipment", () -> IForgeMenuType.create((id, inv, buf) -> new SpaceEquipmentMenu(id, inv)));

    public static final RegistryObject<Codec<? extends ChunkGenerator>> LUNAR_GENERATOR =
            ModRegistries.CHUNK_GENERATORS.register("lunar", () -> LunarChunkGenerator.CODEC);

    private SpaceContent() {}

    public static void init() {
        // charge la classe : les enregistrements sont dans les champs
    }

    public static List<RegistryObject<Item>> items() {
        return ITEMS;
    }

    private static Item.Properties single() {
        return new Item.Properties().stacksTo(1);
    }

    private static BlockBehaviour.Properties stone(float hardness, float resistance) {
        return BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(hardness, resistance)
                .sound(SoundType.STONE).requiresCorrectToolForDrops();
    }

    private static RegistryObject<Item> item(String name, Supplier<? extends Item> factory) {
        RegistryObject<Item> item = ModRegistries.ITEMS.register(name, factory);
        ITEMS.add(item);
        return item;
    }

    private static RegistryObject<Item> suit(String name, ArmorItem.Type type) {
        return item(name, () -> new FusionSuitItem(type, single().rarity(Rarity.EPIC).fireResistant()));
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
