package fr.eriniumgroup.skyzer.world;

import fr.eriniumgroup.skyzer.core.registry.ModRegistries;
import fr.eriniumgroup.skyzer.world.block.BuddingSapCrystalBlock;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.AmethystBlock;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraftforge.registries.RegistryObject;

import java.util.List;
import java.util.function.Supplier;

/** Sève cristallisée et Fusionite : blocs, objets et tags Forge (contrat §3.17). */
public final class SkyzerMaterials {

    public static final RegistryObject<Block> SAP_CRYSTAL_BLOCK = block("sap_crystal_block",
            () -> new AmethystBlock(crystal().strength(1.5F).requiresCorrectToolForDrops()));
    public static final RegistryObject<Block> BUDDING_SAP_CRYSTAL = block("budding_sap_crystal",
            () -> new BuddingSapCrystalBlock(crystal().randomTicks().strength(1.5F).requiresCorrectToolForDrops()
                    .pushReaction(PushReaction.DESTROY)));
    public static final RegistryObject<Block> SMALL_SAP_BUD = block("small_sap_bud", () -> cluster(6, 4, 1));
    public static final RegistryObject<Block> MEDIUM_SAP_BUD = block("medium_sap_bud", () -> cluster(9, 3, 2));
    public static final RegistryObject<Block> LARGE_SAP_BUD = block("large_sap_bud", () -> cluster(12, 3, 4));
    public static final RegistryObject<Block> SAP_CRYSTAL_CLUSTER = block("sap_crystal_cluster", () -> cluster(16, 2, 5));
    public static final RegistryObject<Block> FUSIONITE_ORE = block("fusionite_ore",
            () -> new DropExperienceBlock(BlockBehaviour.Properties.of().mapColor(MapColor.DEEPSLATE).strength(4.5F, 6.0F)
                    .sound(SoundType.DEEPSLATE).lightLevel(s -> 3).requiresCorrectToolForDrops(), UniformInt.of(2, 5)));
    public static final RegistryObject<Block> RAW_FUSIONITE_BLOCK = block("raw_fusionite_block",
            () -> new Block(BlockBehaviour.Properties.of().noOcclusion().mapColor(MapColor.COLOR_PURPLE).strength(5.0F, 6.0F)
                    .requiresCorrectToolForDrops()));
    public static final RegistryObject<Block> FUSIONITE_BLOCK = block("fusionite_block",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_BLUE).strength(5.0F, 6.0F)
                    .sound(SoundType.METAL).requiresCorrectToolForDrops()));

    public static final RegistryObject<Item> SAP_CRYSTAL = item("sap_crystal");
    public static final RegistryObject<Item> RAW_FUSIONITE = item("raw_fusionite");
    public static final RegistryObject<Item> REFINED_FUSIONITE = item("refined_fusionite");

    public static final TagKey<Item> GEMS_SAP_CRYSTAL = forge("gems/sap_crystal");
    public static final TagKey<Item> ORES_FUSIONITE = forge("ores/fusionite");
    public static final TagKey<Item> RAW_FUSIONITE_TAG = forge("raw_materials/fusionite");
    public static final TagKey<Item> INGOTS_FUSIONITE = forge("ingots/fusionite");

    private SkyzerMaterials() {}

    /** Force le chargement de la classe (enregistrement). */
    public static void register() {}

    /** Objets montrés dans l'onglet créatif. */
    public static List<RegistryObject<? extends ItemLike>> shown() {
        return List.of(SAP_CRYSTAL, SAP_CRYSTAL_BLOCK, BUDDING_SAP_CRYSTAL, SMALL_SAP_BUD, MEDIUM_SAP_BUD, LARGE_SAP_BUD,
                SAP_CRYSTAL_CLUSTER, FUSIONITE_ORE, RAW_FUSIONITE, RAW_FUSIONITE_BLOCK, REFINED_FUSIONITE, FUSIONITE_BLOCK);
    }

    private static BlockBehaviour.Properties crystal() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GREEN).sound(SoundType.AMETHYST);
    }

    private static Block cluster(int height, int offset, int light) {
        return new AmethystClusterBlock(height, offset, crystal().forceSolidOn().noOcclusion().strength(1.5F)
                .sound(SoundType.AMETHYST_CLUSTER).lightLevel(s -> light).pushReaction(PushReaction.DESTROY));
    }

    private static RegistryObject<Block> block(String name, Supplier<Block> factory) {
        RegistryObject<Block> block = ModRegistries.BLOCKS.register(name, factory);
        ModRegistries.ITEMS.register(name, () -> new BlockItem(block.get(), new Item.Properties()));
        return block;
    }

    private static RegistryObject<Item> item(String name) {
        return ModRegistries.ITEMS.register(name, () -> new Item(new Item.Properties()));
    }

    private static TagKey<Item> forge(String path) {
        return ItemTags.create(new ResourceLocation("forge", path));
    }
}
