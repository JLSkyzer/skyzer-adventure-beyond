package fr.eriniumgroup.skyzer.gametest;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.schem.PlaceSettings;
import fr.eriniumgroup.skyzer.schem.SchemFile;
import fr.eriniumgroup.skyzer.schem.SchemPlacer;
import fr.eriniumgroup.skyzer.schem.TerrainMode;
import fr.eriniumgroup.skyzer.space.city.CityContent;
import fr.eriniumgroup.skyzer.space.city.block.CityLampBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.Map;

/** Cité Figée (M17) : blocs et structures. */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CityGenGameTests {

    private CityGenGameTests() {}

    @GameTest(template = "empty3x3x3", batch = "m17Blocs")
    public static void leGivreNeFondPasEtLaLampeEclaire(GameTestHelper h) {
        BlockPos at = new BlockPos(1, 2, 1);
        h.setBlock(at, CityContent.ETERNAL_FROST.get());
        h.setBlock(at.east(), Blocks.TORCH);
        BlockPos abs = h.absolutePos(at);
        for (int i = 0; i < 2000; i++) {
            h.getLevel().getBlockState(abs).randomTick(h.getLevel(), abs, h.getLevel().random);
        }
        boolean frost = h.getLevel().getBlockState(abs).is(CityContent.ETERNAL_FROST.get());
        BlockState lamp = CityContent.CITY_LAMP.get().defaultBlockState().setValue(CityLampBlock.LIT, true);
        int light = lamp.getLightEmission();
        h.setBlock(at.east(), Blocks.AIR);
        h.setBlock(at, Blocks.AIR);
        h.assertTrue(frost, "le givre a fondu");
        h.assertTrue(light == 14, "lumière " + light);
        h.succeed();
    }

    private static void place(GameTestHelper h, SchemFile file, BlockPos origin) {
        SchemPlacer.place(h.getLevel(), file, origin,
                new PlaceSettings(Rotation.NONE, Mirror.NONE, TerrainMode.NONE, Map.of())).runToCompletion();
    }

    private static void clear(GameTestHelper h, SchemFile file, BlockPos origin) {
        BlockPos base = origin.offset(file.offset());
        for (BlockPos p : BlockPos.betweenClosed(base, base.offset(file.width(), file.height(), file.length()))) {
            h.getLevel().setBlock(p, Blocks.AIR.defaultBlockState(), 2 | 16);
        }
    }

    @GameTest(template = "empty3x3x3", batch = "m17Quartier")
    public static void quartierSePose(GameTestHelper h) {
        SchemFile market = CitySchems.load(h, "market");
        BlockPos origin = h.absolutePos(new BlockPos(0, 60, 0));
        place(h, market, origin);
        BlockPos base = origin.offset(market.offset());
        int beacons = 0;
        int lamps = 0;
        for (BlockPos p : BlockPos.betweenClosed(base, base.offset(market.width() - 1, market.height() - 1,
                market.length() - 1))) {
            BlockState s = h.getLevel().getBlockState(p);
            beacons += s.is(CityContent.QUARTER_BEACON.get()) ? 1 : 0;
            lamps += s.is(CityContent.CITY_LAMP.get()) ? 1 : 0;
        }
        clear(h, market, origin);
        h.assertTrue(beacons == 1 && lamps >= 8, "phares " + beacons + ", lanternes " + lamps);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "m17Ruine")
    public static void coffreDeRuineAvecSaTableEtVide(GameTestHelper h) {
        SchemFile ruin = CitySchems.load(h, "ruin_small_a");
        BlockPos origin = h.absolutePos(new BlockPos(0, 60, 0));
        place(h, ruin, origin);
        var marker = ruin.markers().stream().filter(m -> m.type().equals("loot_chest")).findFirst().orElseThrow();
        BlockPos at = origin.offset(ruin.offset()).offset(marker.pos());
        ResourceLocation id = net.minecraftforge.registries.ForgeRegistries.BLOCKS
                .getKey(h.getLevel().getBlockState(at).getBlock());
        String table = "";
        if (h.getLevel().getBlockEntity(at) != null) {
            table = h.getLevel().getBlockEntity(at).saveWithoutMetadata().getString("LootTable");
        }
        boolean filled = h.getLevel().getBlockEntity(at) instanceof ChestBlockEntity c
                && c.saveWithoutMetadata().contains("Items");
        clear(h, ruin, origin);
        h.assertTrue(id != null && id.getPath().endsWith("chest"), "pas un coffre : " + id);
        h.assertTrue(table.equals("skyzer_beyond:chests/city_ruin"), "table " + table);
        h.assertTrue(!filled, "coffre prérempli");
        h.succeed();
    }
}
