package fr.eriniumgroup.skyzer.fusion;

import fr.eriniumgroup.skyzer.core.registry.ModRegistries;
import fr.eriniumgroup.skyzer.fusion.port.EnergyPortBlockEntity;
import fr.eriniumgroup.skyzer.fusion.port.ItemPortBlockEntity;
import fr.eriniumgroup.skyzer.fusion.port.KineticPortBlock;
import fr.eriniumgroup.skyzer.fusion.port.KineticPortBlockEntity;
import fr.eriniumgroup.skyzer.fusion.port.ManaPortBlockEntity;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.registries.RegistryObject;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Blocs, objets, menu et type de recette de la Fusion. */
public final class FusionContent {

    private static final List<RegistryObject<Item>> ITEMS = new ArrayList<>();

    public static final RegistryObject<Block> CORE = block("fusion_core", () -> new FusionCoreBlock(metal().noOcclusion()
            .lightLevel(s -> s.getValue(FusionCoreBlock.FORMED) ? 12 : 4)));
    public static final RegistryObject<Block> CASING = block("fusion_casing", () -> new Block(metal()));
    public static final RegistryObject<Block> FRAME = block("fusion_frame", () -> new Block(metal().noOcclusion()
            .isViewBlocking((s, l, p) -> false).isSuffocating((s, l, p) -> false)));
    public static final RegistryObject<Block> MANA_PORT = block("fusion_mana_port",
            () -> new FusionPortBlock(metal(), ManaPortBlockEntity::new));
    public static final RegistryObject<Block> ENERGY_PORT = block("fusion_energy_port",
            () -> new FusionPortBlock(metal(), EnergyPortBlockEntity::new));
    public static final RegistryObject<Block> ITEM_PORT = block("fusion_item_port",
            () -> new FusionPortBlock(metal(), ItemPortBlockEntity::new));
    public static final RegistryObject<Block> KINETIC_PORT = block("fusion_kinetic_port",
            () -> new KineticPortBlock(metal().noOcclusion()));

    public static final RegistryObject<Item> FUSION_ALLOY = item("fusion_alloy_ingot", Rarity.UNCOMMON);
    public static final RegistryObject<Item> STELLAR_ALLOY = item("stellar_alloy_ingot", Rarity.RARE);
    public static final RegistryObject<Item> ENGINE = item("fusion_engine", Rarity.EPIC);
    public static final RegistryObject<Item> TANK = item("fusion_tank", Rarity.EPIC);
    public static final RegistryObject<Item> PLATING = item("fusion_plating", Rarity.EPIC);

    public static final RegistryObject<BlockEntityType<FusionCoreBlockEntity>> CORE_ENTITY =
            ModRegistries.BLOCK_ENTITIES.register("fusion_core",
                    () -> BlockEntityType.Builder.of(FusionCoreBlockEntity::new, CORE.get()).build(null));
    public static final RegistryObject<BlockEntityType<ManaPortBlockEntity>> MANA_PORT_ENTITY =
            ModRegistries.BLOCK_ENTITIES.register("fusion_mana_port",
                    () -> BlockEntityType.Builder.of(ManaPortBlockEntity::new, MANA_PORT.get()).build(null));
    public static final RegistryObject<BlockEntityType<EnergyPortBlockEntity>> ENERGY_PORT_ENTITY =
            ModRegistries.BLOCK_ENTITIES.register("fusion_energy_port",
                    () -> BlockEntityType.Builder.of(EnergyPortBlockEntity::new, ENERGY_PORT.get()).build(null));
    public static final RegistryObject<BlockEntityType<ItemPortBlockEntity>> ITEM_PORT_ENTITY =
            ModRegistries.BLOCK_ENTITIES.register("fusion_item_port",
                    () -> BlockEntityType.Builder.of(ItemPortBlockEntity::new, ITEM_PORT.get()).build(null));
    public static final RegistryObject<BlockEntityType<KineticPortBlockEntity>> KINETIC_PORT_ENTITY =
            ModRegistries.BLOCK_ENTITIES.register("fusion_kinetic_port",
                    () -> BlockEntityType.Builder.of(KineticPortBlockEntity::new, KINETIC_PORT.get()).build(null));

    public static final RegistryObject<MenuType<FusionMenu>> MENU = ModRegistries.MENUS.register("fusion",
            () -> IForgeMenuType.create((id, inv, buf) -> new FusionMenu(id, inv, buf.readBlockPos())));

    public static final RegistryObject<RecipeType<FusionRecipe>> TYPE = ModRegistries.RECIPE_TYPES.register("fusion",
            () -> RecipeType.simple(fr.eriniumgroup.skyzer.SkyzerBeyond.id("fusion")));
    public static final RegistryObject<RecipeSerializer<FusionRecipe>> SERIALIZER =
            ModRegistries.RECIPE_SERIALIZERS.register("fusion", FusionRecipeSerializer::new);

    private FusionContent() {}

    private static BlockBehaviour.Properties metal() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 8.0f)
                .requiresCorrectToolForDrops().sound(SoundType.METAL);
    }

    private static RegistryObject<Block> block(String name, Supplier<Block> factory) {
        RegistryObject<Block> block = ModRegistries.BLOCKS.register(name, factory);
        ITEMS.add(ModRegistries.ITEMS.register(name, () -> new BlockItem(block.get(), new Item.Properties())));
        return block;
    }

    private static RegistryObject<Item> item(String name, Rarity rarity) {
        RegistryObject<Item> item = ModRegistries.ITEMS.register(name, () -> new Item(new Item.Properties().rarity(rarity)));
        ITEMS.add(item);
        return item;
    }

    public static PartKind kindOf(BlockState state) {
        if (state.isAir()) {
            return PartKind.AIR;
        }
        Block b = state.getBlock();
        if (b == CASING.get()) {
            return PartKind.CASING;
        }
        if (b == FRAME.get()) {
            return PartKind.FRAME;
        }
        if (b == MANA_PORT.get()) {
            return PartKind.MANA_PORT;
        }
        if (b == ENERGY_PORT.get()) {
            return PartKind.ENERGY_PORT;
        }
        if (b == KINETIC_PORT.get()) {
            return PartKind.KINETIC_PORT;
        }
        if (b == ITEM_PORT.get()) {
            return PartKind.ITEM_PORT;
        }
        return b == CORE.get() ? PartKind.CORE : PartKind.OTHER;
    }

    public static List<Item> items() {
        return ITEMS.stream().map(RegistryObject::get).toList();
    }

    /** Force le chargement de la classe (enregistrement). */
    public static void init() {}
}
