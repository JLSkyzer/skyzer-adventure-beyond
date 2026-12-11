package fr.eriniumgroup.skyzer.gametest;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.schem.MissingBlocks;
import fr.eriniumgroup.skyzer.schem.PlaceSettings;
import fr.eriniumgroup.skyzer.schem.PlacementTask;
import fr.eriniumgroup.skyzer.schem.SchemFile;
import fr.eriniumgroup.skyzer.schem.SchemMarkers;
import fr.eriniumgroup.skyzer.schem.SchemPlacer;
import fr.eriniumgroup.skyzer.schem.TerrainMode;
import fr.eriniumgroup.skyzer.schem.SchemReader;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.fml.ModList;
import java.util.concurrent.atomic.AtomicInteger;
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
            // Waystones fait partie du pack : le même fichier doit alors y poser le vrai bloc
            if (ModList.get().isLoaded("waystones")) {
                if (repli.is(Blocks.STONE) || MissingBlocks.shared().seen().contains("waystones:waystone")) {
                    h.fail("Waystones présent mais bloc non résolu : " + repli);
                    return;
                }
            } else if (!repli.is(Blocks.STONE)) {
                h.fail("bloc absent : " + repli + " au lieu du bloc de repli minecraft:stone");
                return;
            } else if (!MissingBlocks.shared().seen().contains("waystones:waystone")) {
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

    // ------------------------------------------------------------------ tâche 4 : pose précise (mini_v2 3x3x3, décalage (-1,0,-1))

    /** Ancre au centre du gabarit : les cellules du fichier occupent alors les positions relatives (0..2, 0..2, 0..2). */
    private static BlockPos ancre(GameTestHelper h) {
        return h.absolutePos(new BlockPos(1, 0, 1));
    }

    private static PlacementTask poser(GameTestHelper h, Rotation r) throws IOException {
        PlacementTask t = SchemPlacer.place(h.getLevel(), mini(), ancre(h), new PlaceSettings(r, Mirror.NONE, TerrainMode.NONE, java.util.Map.of()));
        t.runToCompletion();
        return t;
    }

    @GameTest(template = "empty3x3x3")
    public static void poseMiniV2(GameTestHelper h) throws IOException {
        poser(h, Rotation.NONE);
        h.assertBlock(new BlockPos(0, 0, 0), b -> b == Blocks.STONE, "pierre au coin");
        h.assertBlock(new BlockPos(1, 0, 1), b -> b == Blocks.LODESTONE, "lodestone au centre");
        BlockState stairs = h.getBlockState(new BlockPos(0, 1, 0));
        if (!stairs.is(Blocks.OAK_STAIRS) || stairs.getValue(StairBlock.FACING) != Direction.NORTH) {
            h.fail("escalier : " + stairs);
            return;
        }
        if (!(h.getBlockEntity(new BlockPos(2, 1, 0)) instanceof ChestBlockEntity chest) || !chest.getItem(0).is(Items.DIAMOND)) {
            h.fail("coffre sans diamant");
            return;
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void poseRotee(GameTestHelper h) throws IOException {
        poser(h, Rotation.CLOCKWISE_90);
        BlockState stairs = h.getBlockState(new BlockPos(2, 1, 0));
        if (!stairs.is(Blocks.OAK_STAIRS) || stairs.getValue(StairBlock.FACING) != Direction.EAST) {
            h.fail("escalier tourné : " + stairs);
            return;
        }
        if (!(h.getBlockEntity(new BlockPos(2, 1, 2)) instanceof ChestBlockEntity)) {
            h.fail("coffre absent à la position tournée");
            return;
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void airDegageVoidPreserve(GameTestHelper h) throws IOException {
        h.setBlock(new BlockPos(1, 1, 1), Blocks.WHITE_WOOL);   // case « air » du fichier
        h.setBlock(new BlockPos(1, 2, 1), Blocks.WHITE_WOOL);   // case « structure_void » du fichier
        poser(h, Rotation.NONE);
        h.assertBlock(new BlockPos(1, 1, 1), b -> b == Blocks.AIR, "air du fichier doit dégager");
        h.assertBlock(new BlockPos(1, 2, 1), b -> b == Blocks.WHITE_WOOL, "structure_void doit préserver");
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void blockEntityEtEntite(GameTestHelper h) throws IOException {
        poser(h, Rotation.NONE);
        Vec3 attendu = Vec3.atCenterOf(ancre(h)).add(0.0, -0.5, 0.0);   // (1.5, 1.0, 1.5) relatif au gabarit = ancre + (0.5, 1, 0.5)
        Vec3 pos = new Vec3(ancre(h).getX() + 0.5, ancre(h).getY() + 1.0, ancre(h).getZ() + 0.5);
        if (h.getLevel().getEntitiesOfClass(ArmorStand.class, new AABB(pos, pos).inflate(0.3, 0.3, 0.3)).isEmpty()) {
            h.fail("porte-armure absent près de " + pos + " (attendu " + attendu + ")");
            return;
        }
        h.succeed();
    }

    private static final AtomicInteger MARQUEUR_APPELS = new AtomicInteger();
    private static volatile String marqueurValeur = "";

    @GameTest(template = "empty3x3x3")
    public static void marqueurAppele(GameTestHelper h) throws IOException {
        if (!SchemMarkers.isRegistered("test")) {
            SchemMarkers.register("test", (level, worldPos, rotation, data, random) -> {
                MARQUEUR_APPELS.incrementAndGet();
                marqueurValeur = data.getString("k");
            });
        }
        MARQUEUR_APPELS.set(0);
        poser(h, Rotation.NONE);
        if (MARQUEUR_APPELS.get() != 1 || !marqueurValeur.equals("v")) {
            h.fail("appels " + MARQUEUR_APPELS.get() + ", k=" + marqueurValeur);
            return;
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void marqueurEnregistreConnu(GameTestHelper h) {
        if (SchemMarkers.isRegistered("test_connu") || SchemMarkers.isRegistered("inconnu")) {
            h.fail("un type non enregistré est déclaré connu");
            return;
        }
        SchemMarkers.register("test_connu", (level, worldPos, rotation, data, random) -> { });
        if (!SchemMarkers.isRegistered("test_connu") || SchemMarkers.isRegistered("inconnu")) {
            h.fail("enregistrement non reflété");
            return;
        }
        try {
            SchemMarkers.register("test_connu", (level, worldPos, rotation, data, random) -> { });
            h.fail("double enregistrement accepté");
        } catch (IllegalStateException e) {
            h.succeed();
        }
    }

    @GameTest(template = "empty3x3x3", timeoutTicks = 40)
    public static void poseRepartieSurPlusieursTicks(GameTestHelper h) throws IOException {
        PlacementTask t = SchemPlacer.place(h.getLevel(), mini(), ancre(h), PlaceSettings.DEFAULT, 5);
        h.runAfterDelay(1, () -> {
            if (t.done()) {
                h.fail("pose terminée dès le premier tick malgré 5 blocs par tick");
            }
        });
        h.runAfterDelay(12, () -> {
            if (!t.done()) {
                h.fail("pose pas terminée au bout de 12 ticks, progression " + t.progress());
            } else {
                h.succeed();
            }
        });
    }

    // ------------------------------------------------------------------ tâche 5 : terrassement (plateforme à y = 150, loin du relief)

    private static final int Y0 = 150;

    private static void plateforme(GameTestHelper h, BlockState haut, BlockState dessous, BlockState profond) {
        BlockPos a = ancre(h);
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                for (int y = Y0 - 6; y <= Y0; y++) {
                    BlockState s = y == Y0 ? haut : (y >= Y0 - 3 ? dessous : profond);
                    h.getLevel().setBlock(new BlockPos(a.getX() + dx, y, a.getZ() + dz), s, 2);
                }
            }
        }
    }

    private static void nettoyer(GameTestHelper h) {
        BlockPos a = ancre(h);
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                for (int y = Y0 - 8; y <= Y0 + 16; y++) {
                    h.getLevel().setBlock(new BlockPos(a.getX() + dx, y, a.getZ() + dz), Blocks.AIR.defaultBlockState(), 2);
                }
            }
        }
    }

    private static void poserEnterre(GameTestHelper h) throws IOException {
        BlockPos o = new BlockPos(ancre(h).getX(), Y0 + 11, ancre(h).getZ());
        SchemPlacer.place(h.getLevel(), mini(), o, new PlaceSettings(Rotation.NONE, Mirror.NONE, TerrainMode.BURIED, java.util.Map.of())).runToCompletion();
    }

    private static BlockState en(GameTestHelper h, int dy) {
        BlockPos a = ancre(h);
        return h.getLevel().getBlockState(new BlockPos(a.getX(), Y0 + dy, a.getZ()));
    }

    @GameTest(template = "empty3x3x3")
    public static void remblaiSousLaStructure(GameTestHelper h) throws IOException {
        plateforme(h, Blocks.GRASS_BLOCK.defaultBlockState(), Blocks.DIRT.defaultBlockState(), Blocks.STONE.defaultBlockState());
        BlockPos a = ancre(h);
        h.getLevel().setBlock(new BlockPos(a.getX() + 1, Y0 - 2, a.getZ()), Blocks.AIR.defaultBlockState(), 2);   // trou sous le sol
        poserEnterre(h);
        try {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    for (int y = Y0 - 5; y <= Y0 + 10; y++) {
                        BlockState s = h.getLevel().getBlockState(new BlockPos(a.getX() + dx, y, a.getZ() + dz));
                        if (s.isAir() || !s.getFluidState().isEmpty()) {
                            h.fail("case vide à (" + dx + "," + (y - Y0) + "," + dz + ") entre le sol et la structure : " + s);
                            return;
                        }
                    }
                }
            }
            h.succeed();
        } finally {
            nettoyer(h);
        }
    }

    @GameTest(template = "empty3x3x3")
    public static void remblaiSurfaceDuBiomeHerbe(GameTestHelper h) throws IOException {
        plateforme(h, Blocks.GRASS_BLOCK.defaultBlockState(), Blocks.DIRT.defaultBlockState(), Blocks.STONE.defaultBlockState());
        poserEnterre(h);
        try {
            String attendu = "stone x6, dirt x3, grass_block";
            boolean ok = true;
            for (int dy = 1; dy <= 6; dy++) {
                ok &= en(h, dy).is(Blocks.STONE);
            }
            for (int dy = 7; dy <= 9; dy++) {
                ok &= en(h, dy).is(Blocks.DIRT);
            }
            ok &= en(h, 10).is(Blocks.GRASS_BLOCK);
            if (!ok) {
                StringBuilder sb = new StringBuilder();
                for (int dy = 1; dy <= 10; dy++) {
                    sb.append(en(h, dy).getBlock().getName().getString()).append(' ');
                }
                h.fail("colonne remblayée : " + sb + "(attendu " + attendu + ")");
                return;
            }
            h.succeed();
        } finally {
            nettoyer(h);
        }
    }

    @GameTest(template = "empty3x3x3")
    public static void remblaiSurfaceDuBiomeSable(GameTestHelper h) throws IOException {
        plateforme(h, Blocks.SAND.defaultBlockState(), Blocks.SANDSTONE.defaultBlockState(), Blocks.STONE.defaultBlockState());
        poserEnterre(h);
        try {
            if (!en(h, 10).is(Blocks.SAND) || !en(h, 9).is(Blocks.SANDSTONE) || !en(h, 7).is(Blocks.SANDSTONE) || !en(h, 6).is(Blocks.STONE)) {
                h.fail("sable : haut " + en(h, 10) + ", dessous " + en(h, 9) + ", " + en(h, 7) + ", " + en(h, 6));
                return;
            }
            h.succeed();
        } finally {
            nettoyer(h);
        }
    }

    // ------------------------------------------------------------------ tâche 6 : pièce de génération découpée par chunk

    @GameTest(template = "empty3x3x3")
    public static void pieceSeDecoupeParChunk(GameTestHelper h) throws IOException {
        net.minecraft.world.level.ChunkPos cp = new net.minecraft.world.level.ChunkPos(ancre(h));
        BlockPos origin = new BlockPos(cp.getMaxBlockX() + 1, Y0, cp.getMinBlockZ() + 5);   // la pièce chevauche deux chunks
        SchemFile f = mini();
        fr.eriniumgroup.skyzer.schem.SchemPiece piece = new fr.eriniumgroup.skyzer.schem.SchemPiece("test/mini_v2", f, origin, Rotation.NONE, Mirror.NONE);
        net.minecraft.world.level.levelgen.structure.BoundingBox premier = new net.minecraft.world.level.levelgen.structure.BoundingBox(
                cp.getMinBlockX(), Y0 - 2, cp.getMinBlockZ(), cp.getMaxBlockX(), Y0 + 10, cp.getMaxBlockZ());
        try {
            piece.postProcess(h.getLevel(), h.getLevel().structureManager(), h.getLevel().getChunkSource().getGenerator(), h.getLevel().getRandom(),
                    premier, cp, origin);
            BlockState dedans = h.getLevel().getBlockState(new BlockPos(origin.getX() - 1, Y0, origin.getZ()));
            BlockState dehors = h.getLevel().getBlockState(new BlockPos(origin.getX(), Y0, origin.getZ()));
            if (!dedans.is(Blocks.STONE)) {
                h.fail("case du premier chunk non posée : " + dedans);
                return;
            }
            if (!dehors.isAir()) {
                h.fail("case hors de la boîte du chunk posée : " + dehors);
                return;
            }
            h.succeed();
        } finally {
            for (int dx = -2; dx <= 3; dx++) {
                for (int dy = -1; dy <= 4; dy++) {
                    for (int dz = -2; dz <= 3; dz++) {
                        h.getLevel().setBlock(origin.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 2);
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------------ tâche 7 : commande /skz schem place

    private static int commande(GameTestHelper h, String c) {
        var server = h.getLevel().getServer();
        try {
            return server.getCommands().getDispatcher().execute(c, server.createCommandSourceStack().withLevel(h.getLevel()));
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            return -2;
        }
    }

    @GameTest(template = "empty3x3x3")
    public static void commandePlace(GameTestHelper h) {
        BlockPos o = new BlockPos(ancre(h).getX(), Y0, ancre(h).getZ());
        int r = commande(h, "skz schem place test/mini_v2 " + o.getX() + " " + o.getY() + " " + o.getZ() + " cw90");
        if (r != 1) {
            h.fail("commande refusée : " + r);
            return;
        }
        h.runAfterDelay(5, () -> {
            BlockState centre = h.getLevel().getBlockState(o);
            BlockState escalier = h.getLevel().getBlockState(o.offset(1, 1, -1));   // cellule (0,1,0) du fichier tournée de 90° autour de l'ancre
            boolean ok = centre.is(Blocks.LODESTONE) && escalier.is(Blocks.OAK_STAIRS);
            for (int dx = -2; dx <= 2; dx++) {
                for (int dy = -1; dy <= 4; dy++) {
                    for (int dz = -2; dz <= 2; dz++) {
                        h.getLevel().setBlock(o.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 2);
                    }
                }
            }
            if (ok) {
                h.succeed();
            } else {
                h.fail("structure absente après la commande : centre " + centre + ", escalier " + escalier);
            }
        });
    }

    @GameTest(template = "empty3x3x3")
    public static void nomInconnu(GameTestHelper h) {
        BlockPos o = new BlockPos(ancre(h).getX(), Y0, ancre(h).getZ());
        int r = commande(h, "skz schem place test/inexistant " + o.getX() + " " + o.getY() + " " + o.getZ());
        if (r != 0 || !h.getLevel().getBlockState(o).isAir()) {
            h.fail("nom inconnu : résultat " + r + ", bloc " + h.getLevel().getBlockState(o));
            return;
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void nomInvalide(GameTestHelper h) {
        BlockPos o = new BlockPos(ancre(h).getX(), Y0, ancre(h).getZ());
        int r = commande(h, "skz schem place ../x " + o.getX() + " " + o.getY() + " " + o.getZ());
        if (r != 0 || !h.getLevel().getBlockState(o).isAir()) {
            h.fail("nom invalide : résultat " + r);
            return;
        }
        h.succeed();
    }
}
