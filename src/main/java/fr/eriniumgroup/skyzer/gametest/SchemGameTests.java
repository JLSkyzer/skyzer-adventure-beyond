package fr.eriniumgroup.skyzer.gametest;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.schem.MissingBlocks;
import fr.eriniumgroup.skyzer.schem.SchemFile;
import fr.eriniumgroup.skyzer.schem.SchemReader;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.io.IOException;
import java.io.InputStream;

/** Structures {@code .schem} (M12bis). */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SchemGameTests {

    private SchemGameTests() {}

    private static SchemFile mini() throws IOException {
        try (InputStream in = SchemGameTests.class.getResourceAsStream("/assets/skyzer_beyond/schem/test/mini_v2.schem")) {
            return SchemReader.read(in);
        }
    }

    @GameTest(template = "empty3x3x3")
    public static void paletteAvecModAbsent(GameTestHelper h) {
        MissingBlocks.shared().clear();
        try {
            SchemFile f = mini();
            int waystone = f.palette().indexOf("waystones:waystone[facing=north,half=lower,waterlogged=false]");
            if (waystone < 0) {
                h.fail("bloc de mod absent introuvable dans la palette de mini_v2");
                return;
            }
            BlockState repli = f.resolvedPalette().state(waystone);
            if (!repli.is(Blocks.STONE)) {
                h.fail("bloc absent : " + repli + " au lieu du bloc de repli minecraft:stone");
                return;
            }
            if (!MissingBlocks.shared().seen().contains("waystones:waystone")) {
                h.fail("avertissement non enregistré : " + MissingBlocks.shared().seen());
                return;
            }
            if (f.resolvedPalette().state(f.palette().indexOf("minecraft:lodestone")).getBlock() != Blocks.LODESTONE) {
                h.fail("un bloc vanilla n'est pas résolu");
                return;
            }
        } catch (IOException e) {
            h.fail("lecture : " + e);
            return;
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void proprieteInconnueDonneEtatParDefaut(GameTestHelper h) {
        MissingBlocks.shared().clear();
        var palette = fr.eriniumgroup.skyzer.schem.SchemPalette.resolve(java.util.List.of("minecraft:oak_stairs[inconnue=oui]", "minecraft:structure_void", "minecraft:air"),
                net.minecraft.core.registries.BuiltInRegistries.BLOCK.asLookup(), Blocks.STONE.defaultBlockState(), MissingBlocks.shared());
        if (!palette.state(0).is(Blocks.OAK_STAIRS)) {
            h.fail("propriété inconnue : " + palette.state(0));
            return;
        }
        if (!palette.isVoid(1) || !palette.isAir(2) || palette.isAir(0)) {
            h.fail("air/vide mal repérés");
            return;
        }
        h.succeed();
    }
}
