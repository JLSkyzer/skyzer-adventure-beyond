package fr.eriniumgroup.skyzer.gametest;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.world.SkyzerMaterials;
import fr.eriniumgroup.skyzer.world.WorldFlags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

/** Matériaux, recettes et géodes (M13). */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class WorldGameTests {

    private WorldGameTests() {}

    private static void tagged(GameTestHelper h, Item item, TagKey<Item> tag) {
        h.assertTrue(new ItemStack(item).is(tag), item + " absent de " + tag.location());
    }

    @GameTest(template = "empty3x3x3")
    public static void tagsDesMateriaux(GameTestHelper h) {
        tagged(h, SkyzerMaterials.SAP_CRYSTAL.get(), SkyzerMaterials.GEMS_SAP_CRYSTAL);
        tagged(h, SkyzerMaterials.FUSIONITE_ORE.get().asItem(), SkyzerMaterials.ORES_FUSIONITE);
        tagged(h, SkyzerMaterials.RAW_FUSIONITE.get(), SkyzerMaterials.RAW_FUSIONITE_TAG);
        tagged(h, SkyzerMaterials.REFINED_FUSIONITE.get(), SkyzerMaterials.INGOTS_FUSIONITE);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void minerauLacheBrute(GameTestHelper h) {
        BlockPos pos = new BlockPos(1, 1, 1);
        h.setBlock(pos, SkyzerMaterials.FUSIONITE_ORE.get());
        List<ItemStack> drops = Block.getDrops(h.getBlockState(pos), h.getLevel(), h.absolutePos(pos), null, null,
                new ItemStack(Items.DIAMOND_PICKAXE));
        h.assertTrue(drops.size() == 1 && drops.get(0).is(SkyzerMaterials.RAW_FUSIONITE.get()) && drops.get(0).getCount() == 1,
                "butin du minerai : " + drops);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void recettesChargees(GameTestHelper h) {
        ResourceLocation id = SkyzerBeyond.id("create/crushing/fusionite_ore");
        h.assertTrue(h.getLevel().getRecipeManager().byKey(id).isPresent(), "recette absente : " + id);
        h.succeed();
    }

    /**
     * Géodes coupées, la recette chargée garde la vitre ; la branche à Sève du même fichier, lue comme au chargement,
     * accepte le cristal. La Borne et les deux terminaux suivent la même règle.
     */
    @GameTest(template = "empty3x3x3")
    public static void seveDansLesRecettes(GameTestHelper h) {
        boolean geodes = WorldFlags.enabled(WorldFlags.SAP_GEODES);
        ItemStack sap = new ItemStack(SkyzerMaterials.SAP_CRYSTAL.get());
        ItemStack loaded = geodes ? sap : new ItemStack(Items.GLASS_PANE);
        for (String name : new String[]{"borne", "terminal_commande", "shipping_terminal"}) {
            ResourceLocation id = SkyzerBeyond.id(name);
            Recipe<?> recipe = h.getLevel().getRecipeManager().byKey(id).orElse(null);
            h.assertTrue(recipe != null, "recette absente : " + id);
            h.assertTrue(recipe.getIngredients().stream().anyMatch(i -> i.test(loaded)), name + " : " + loaded + " refusé");
            Recipe<?> withSap = RecipeManager.fromJson(id, sapBranch(name));
            h.assertTrue(withSap.getIngredients().stream().anyMatch(i -> i.test(sap)), name + " : la Sève n'y entre pas");
        }
        h.succeed();
    }

    private static JsonObject sapBranch(String name) {
        String path = "/data/skyzer_beyond/recipes/" + name + ".json";
        try (var in = SkyzerBeyond.class.getResourceAsStream(path)) {
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject()
                    .getAsJsonArray("recipes").get(0).getAsJsonObject().getAsJsonObject("recipe");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @GameTest(template = "empty3x3x3")
    public static void bourgeonFaitPousser(GameTestHelper h) {
        BlockPos center = new BlockPos(1, 1, 1);
        for (Direction d : Direction.values()) {
            h.setBlock(center.relative(d), Blocks.AIR);
        }
        h.setBlock(center, SkyzerMaterials.BUDDING_SAP_CRYSTAL.get());
        RandomSource random = RandomSource.create(42L);
        BlockPos at = h.absolutePos(center);
        for (int i = 0; i < 2000; i++) {
            h.getBlockState(center).randomTick(h.getLevel(), at, random);
        }
        boolean grown = false;
        for (Direction d : Direction.values()) {
            grown |= h.getBlockState(center.relative(d)).getBlock() instanceof AmethystClusterBlock;
        }
        h.assertTrue(grown, "aucune grappe n'a poussé");
        h.succeed();
    }

    /** La géode déborde du gabarit : elle se pose dans un cube de pierre en hauteur, seul dans son lot. */
    @GameTest(template = "empty3x3x3", batch = "m13Geode")
    public static void geodePosable(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos origin = h.absolutePos(new BlockPos(1, 80, 1));
        ConfiguredFeature<?, ?> geode = level.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE)
                .get(SkyzerBeyond.id("sap_geode"));
        h.assertTrue(geode != null, "géode non déclarée");
        BlockPos from = origin.offset(-4, -4, -4), to = origin.offset(14, 14, 14);
        fill(level, from, to, Blocks.STONE.defaultBlockState());
        boolean found = false;
        boolean enabled = WorldFlags.GENERATE_SAP_GEODES.get();
        try {
            // la géode ne se pose que contenu activé (coupé par défaut)
            WorldFlags.GENERATE_SAP_GEODES.set(true);
            h.assertTrue(geode.place(level, level.getChunkSource().getGenerator(), RandomSource.create(42L), origin),
                    "géode refusée");
            for (BlockPos p : BlockPos.betweenClosed(from, to)) {
                if (level.getBlockState(p).is(SkyzerMaterials.SAP_CRYSTAL_BLOCK.get())) {
                    found = true;
                    break;
                }
            }
        } finally {
            WorldFlags.GENERATE_SAP_GEODES.set(enabled);
            fill(level, from, to, Blocks.AIR.defaultBlockState());
        }
        h.assertTrue(found, "aucun bloc de Sève");
        h.succeed();
    }

    private static void fill(ServerLevel level, BlockPos from, BlockPos to, BlockState state) {
        for (BlockPos p : BlockPos.betweenClosed(from, to)) {
            level.setBlock(p, state, Block.UPDATE_CLIENTS);
        }
    }
}
