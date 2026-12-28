package fr.eriniumgroup.skyzer.gametest;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.chronicles.ChronicleRepository;
import fr.eriniumgroup.skyzer.chronicles.LoadReport;
import fr.eriniumgroup.skyzer.schem.SchemLibrary;
import fr.eriniumgroup.skyzer.schem.SchemMarker;
import fr.eriniumgroup.skyzer.schem.SchemMarkers;
import fr.eriniumgroup.skyzer.schem.SchemPiece;
import fr.eriniumgroup.skyzer.spawn.tavern.Rumor;
import fr.eriniumgroup.skyzer.spawn.tavern.RumorBoard;
import fr.eriniumgroup.skyzer.spawn.tavern.RumorSources;
import fr.eriniumgroup.skyzer.world.SkyzerMaterials;
import fr.eriniumgroup.skyzer.world.WorldFlags;
import fr.eriniumgroup.skyzer.world.ruin.RuinContent;
import fr.eriniumgroup.skyzer.world.ruin.RuinEvents;
import fr.eriniumgroup.skyzer.world.ruin.RuinKey;
import fr.eriniumgroup.skyzer.world.ruin.RuinLocator;
import fr.eriniumgroup.skyzer.world.ruin.RuinRumorSource;
import fr.eriniumgroup.skyzer.world.ruin.RuinTracker;
import fr.eriniumgroup.skyzer.world.ruin.SapDoorBlock;
import fr.eriniumgroup.skyzer.world.ruin.SapSocketBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

/** Matériaux, énigmes et Ruines (M13). */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RuinGameTests {

    private static final String[] FAMILIES = {"seve", "engrenage", "etoiles"};
    private static final String[] SIZES = {"small", "medium", "complex"};

    private RuinGameTests() {}

    private static void use(GameTestHelper h, ServerPlayer p, BlockPos rel) {
        BlockPos at = h.absolutePos(rel);
        BlockState state = h.getLevel().getBlockState(at);
        state.use(h.getLevel(), p, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false));
    }

    private static boolean open(GameTestHelper h, BlockPos rel) {
        return h.getBlockState(rel).getValue(SapDoorBlock.OPEN);
    }

    @GameTest(template = "empty3x3x3", timeoutTicks = 400)
    public static void socleOuvreLaPorte(GameTestHelper h) {
        BlockPos socket = new BlockPos(0, 1, 1), low = new BlockPos(2, 1, 1), high = new BlockPos(2, 2, 1);
        h.setBlock(socket, RuinContent.SAP_SOCKET.get().defaultBlockState());
        h.setBlock(low, RuinContent.SAP_DOOR.get().defaultBlockState());
        h.setBlock(high, RuinContent.SAP_DOOR.get().defaultBlockState());
        ServerPlayer p = TestPlayers.join(h, "m13Socle");
        p.setGameMode(GameType.SURVIVAL);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(SkyzerMaterials.SAP_CRYSTAL.get(), 2));
        use(h, p, socket);
        use(h, p, socket);
        h.assertTrue(h.getBlockState(socket).getValue(SapSocketBlock.CHARGED), "socle non chargé");
        h.assertTrue(open(h, low) && open(h, high), "porte non ouverte");
        h.assertTrue(p.getMainHandItem().getCount() == 1, "un seul cristal consommé : " + p.getMainHandItem());
        h.runAfterDelay(260, () -> {
            h.assertTrue(!h.getBlockState(socket).getValue(SapSocketBlock.CHARGED), "socle encore chargé");
            h.assertTrue(!open(h, low) && !open(h, high), "porte restée ouverte");
            h.succeed();
        });
    }

    @GameTest(template = "empty3x3x3")
    public static void porteIncassable(GameTestHelper h) {
        BlockPos pos = new BlockPos(1, 1, 1);
        h.setBlock(pos, RuinContent.SAP_DOOR.get().defaultBlockState());
        ServerPlayer p = TestPlayers.join(h, "m13Porte");
        p.setGameMode(GameType.SURVIVAL);
        BlockPos at = h.absolutePos(pos);
        BlockState natural = h.getBlockState(pos);
        h.assertTrue(natural.getDestroyProgress(p, h.getLevel(), at) == 0, "porte naturelle cassable");
        h.assertTrue(natural.getBlock().getExplosionResistance() >= 3_600_000F, "porte soufflable");
        BlockState placed = natural.setValue(SapDoorBlock.NATURAL, false);
        h.assertTrue(placed.getDestroyProgress(p, h.getLevel(), at) > 0, "porte posée par un joueur incassable");
        h.assertTrue(Block.getDrops(natural, h.getLevel(), at, null).isEmpty(), "porte naturelle rendue");
        h.assertTrue(Block.getDrops(placed, h.getLevel(), at, null).size() == 1, "porte de joueur perdue");
        BlockState socket = RuinContent.SAP_SOCKET.get().defaultBlockState();
        h.assertTrue(Block.getDrops(socket, h.getLevel(), at, null).isEmpty(), "socle naturel rendu");
        h.assertTrue(Block.getDrops(socket.setValue(SapSocketBlock.NATURAL, false), h.getLevel(), at, null).size() == 1,
                "socle de joueur perdu");
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", timeoutTicks = 200)
    public static void leviersDansLOrdre(GameTestHelper h) {
        BlockPos socket = new BlockPos(1, 1, 1), door = new BlockPos(1, 2, 1);
        // code 3 = face, gauche, droite ; face au nord : gauche = est, droite = ouest
        h.setBlock(socket, RuinContent.SAP_SOCKET.get().defaultBlockState().setValue(SapSocketBlock.CODE, 3));
        h.setBlock(door, RuinContent.SAP_DOOR.get().defaultBlockState());
        for (Direction d : new Direction[]{Direction.NORTH, Direction.EAST, Direction.WEST}) {
            h.setBlock(socket.relative(d), Blocks.LEVER.defaultBlockState()
                    .setValue(LeverBlock.FACE, AttachFace.WALL).setValue(LeverBlock.FACING, d));
        }
        pull(h, socket.east());
        pull(h, socket.north());
        pull(h, socket.west());
        h.assertTrue(!h.getBlockState(socket).getValue(SapSocketBlock.CHARGED), "mauvais ordre accepté");
        pull(h, socket.east());
        pull(h, socket.north());
        pull(h, socket.west());
        pull(h, socket.north());
        pull(h, socket.east());
        pull(h, socket.west());
        h.assertTrue(h.getBlockState(socket).getValue(SapSocketBlock.CHARGED), "bon ordre refusé");
        h.assertTrue(open(h, door), "porte fermée");
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void redstoneNOuvrePasUnePorteNaturelle(GameTestHelper h) {
        BlockPos door = new BlockPos(1, 1, 1);
        h.setBlock(door, RuinContent.SAP_DOOR.get().defaultBlockState());
        h.setBlock(door.east(), Blocks.REDSTONE_BLOCK);
        h.assertTrue(!open(h, door), "une porte naturelle obéit à la redstone");
        h.setBlock(door.east(), Blocks.AIR);
        h.setBlock(door, RuinContent.SAP_DOOR.get().defaultBlockState().setValue(SapDoorBlock.NATURAL, false));
        h.setBlock(door.east(), Blocks.REDSTONE_BLOCK);
        h.assertTrue(open(h, door), "une porte de joueur ignore la redstone");
        h.succeed();
    }

    private static void pull(GameTestHelper h, BlockPos rel) {
        BlockPos at = h.absolutePos(rel);
        BlockState state = h.getLevel().getBlockState(at);
        ((LeverBlock) state.getBlock()).pull(state, h.getLevel(), at);
    }

    @GameTest(template = "empty3x3x3")
    public static void coffreAvecTable(GameTestHelper h) {
        BlockPos pos = new BlockPos(1, 1, 1);
        CompoundTag data = new CompoundTag();
        data.putString("table", "skyzer_beyond:chests/ruins/seve/small");
        data.putString("facing", "east");
        SchemMarkers.apply(new SchemMarker("loot_chest", BlockPos.ZERO, data), h.getLevel(), h.absolutePos(pos),
                Rotation.NONE, h.getLevel().getRandom());
        h.assertTrue(h.getBlockEntity(pos) instanceof ChestBlockEntity, "pas de coffre");
        CompoundTag saved = h.getBlockEntity(pos).saveWithoutMetadata();
        h.assertTrue(saved.getString("LootTable").equals("skyzer_beyond:chests/ruins/seve/small"), "table : " + saved);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void tablesDeButinChargees(GameTestHelper h) {
        var loot = h.getLevel().getServer().getLootData();
        for (String family : FAMILIES) {
            for (String size : SIZES) {
                ResourceLocation id = SkyzerBeyond.id("chests/ruins/" + family + "/" + size);
                h.assertTrue(loot.getLootTable(id) != LootTable.EMPTY, "table absente : " + id);
            }
        }
        for (String kind : new String[]{"warden", "sapcaster", "drone", "colossus"}) {
            ResourceLocation id = SkyzerBeyond.id("entities/sentinel_" + kind);
            h.assertTrue(loot.getLootTable(id) != LootTable.EMPTY, "table absente : " + id);
        }
        h.assertTrue(loot.getLootTable(SkyzerBeyond.id("blocks/fusionite_ore")) != LootTable.EMPTY, "minerai sans butin");
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void borneALaSeveParDefaut(GameTestHelper h) {
        h.assertTrue(WorldFlags.enabled(WorldFlags.SAP_GEODES), "géodes coupées par défaut");
        h.assertTrue(WorldFlags.enabled(WorldFlags.RUINS), "ruines coupées par défaut");
        var recipe = h.getLevel().getRecipeManager().byKey(SkyzerBeyond.id("borne")).orElse(null);
        h.assertTrue(recipe != null, "Borne sans recette");
        h.assertTrue(recipe.getIngredients().stream()
                .anyMatch(i -> i.test(new ItemStack(SkyzerMaterials.SAP_CRYSTAL.get()))), "la Sève n'entre pas dans la Borne");
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void rumeurCoupeeAvecLesRuines(GameTestHelper h) {
        h.assertTrue(new RuinRumorSource().rumors(h.getLevel(), h.absolutePos(BlockPos.ZERO), h.getLevel().getRandom()).isEmpty(),
                "rumeur de Ruine alors qu'elles sont coupées");
        h.succeed();
    }

    /** Le monde plat n'a aucun biome de Ruine : biome et présence sont forcés, le reste de la recherche est le vrai. */
    @GameTest(template = "empty3x3x3", batch = "m13Rumeur")
    public static void rumeurNommeUneRuine(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos board = h.absolutePos(BlockPos.ZERO);
        RuinRumorSource source = new RuinRumorSource((l, b) -> RuinLocator.nearest(level, board, 8, (s, c) -> true, (s, c) -> true));
        RuinTracker tracker = RuinTracker.get(level.getServer());
        ServerPlayer visiteur = TestPlayers.join(h, "RuV"), autre = TestPlayers.join(h, "RuA");
        RuinKey first = null;
        RumorSources.unregister("ruin");
        RumorSources.register(source);
        RumorBoard.day = () -> "ruines-" + System.nanoTime() / 60_000_000_000L;
        try {
            var rumors = source.rumors(level, board, level.getRandom());
            h.assertTrue(rumors.size() == 8, "rumeurs : " + rumors.size());
            first = RuinKey.parse(rumors.get(0).place()).orElseThrow();
            tracker.discover(first, visiteur.getUUID());
            h.assertTrue(source.known(visiteur, rumors.get(0).place()) && !source.known(autre, rumors.get(0).place()),
                    "l'exploration ne se compte pas joueur par joueur");
            RumorBoard tableau = RumorBoard.get(level.getServer());
            tableau.ensureToday(level, board);
            List<String> lieux = tableau.rumors().stream().filter(r -> r.sourceId().equals("ruin")).map(Rumor::place).toList();
            java.util.function.Function<ServerPlayer, List<String>> lus = p -> tableau.visibleTo(p).stream().map(tableau::rumor)
                    .filter(r -> r.sourceId().equals("ruin")).map(Rumor::place).toList();
            h.assertTrue(lieux.isEmpty() || lus.apply(visiteur).equals(List.of(lieux.get(1))) && lus.apply(autre).equals(List.of(lieux.get(0))),
                    "lieux lus : " + lus.apply(visiteur) + " et " + lus.apply(autre) + " parmi " + lieux);
        } finally {
            RumorBoard.day = () -> java.time.LocalDate.now().toString();
            RumorSources.unregister("ruin");
            RumorSources.register(new RuinRumorSource());
            if (first != null) {
                tracker.reset(first);
            }
            TestPlayers.leave(visiteur);
            TestPlayers.leave(autre);
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void structuresDeclarees(GameTestHelper h) {
        var access = h.getLevel().registryAccess();
        var structures = access.registryOrThrow(Registries.STRUCTURE);
        var sets = access.registryOrThrow(Registries.STRUCTURE_SET);
        for (String family : FAMILIES) {
            for (String size : SIZES) {
                h.assertTrue(structures.get(SkyzerBeyond.id("ruins/" + family + "/" + size)) != null, family + " " + size);
                h.assertTrue(sets.get(SkyzerBeyond.id("ruins_" + family + "_" + size)) != null, "ensemble " + family + " " + size);
            }
        }
        h.assertTrue(structures.getTag(RuinKey.RUINS).map(t -> t.size()).orElse(0) == 9, "tag des Ruines incomplet");
        h.succeed();
    }

    /** La structure ne se génère pas tant qu'elle est coupée ; activée, elle produit une pièce (sans rien poser). */
    @GameTest(template = "empty3x3x3", batch = "m13Generation")
    public static void structureSelonLeReglage(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Structure structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE)
                .get(SkyzerBeyond.id("ruins/seve/small"));
        boolean generatedWhenOff;
        WorldFlags.GENERATE_RUINS.set(false);
        try {
            generatedWhenOff = generate(level, structure, new ChunkPos(400, 400)).isValid();
        } finally {
            WorldFlags.GENERATE_RUINS.set(true);
        }
        h.assertTrue(!generatedWhenOff, "générée alors qu'elle est coupée");
        boolean valid = false;
        for (int i = 0; i < 40 && !valid; i++) {
            valid = generate(level, structure, new ChunkPos(400 + i * 17, 400 - i * 13)).isValid();
        }
        h.assertTrue(valid, "aucun point de génération");
        h.succeed();
    }

    private static StructureStart generate(ServerLevel level, Structure structure, ChunkPos chunk) {
        var source = level.getChunkSource();
        return structure.generate(level.registryAccess(), source.getGenerator(), source.getGenerator().getBiomeSource(),
                source.randomState(), level.getStructureManager(), level.getSeed(), chunk, 0, level, biome -> true);
    }

    @GameTest(template = "empty3x3x3")
    public static void cleDeRuineSeRelit(GameTestHelper h) {
        RuinKey key = new RuinKey(h.getLevel().dimension(), new ChunkPos(-5, 12));
        var tag = RuinKey.CODEC.encodeStart(NbtOps.INSTANCE, key).result().orElseThrow();
        h.assertTrue(key.equals(RuinKey.CODEC.parse(NbtOps.INSTANCE, tag).result().orElse(null)), "clé altérée : " + tag);
        h.succeed();
    }

    /**
     * Inscrit dans le chunk le départ d'une Ruine dont la pièce couvre la case donnée, comme le ferait la génération.
     * Rendre {@link #remove} à la fin du test.
     */
    static RuinKey install(GameTestHelper h, BlockPos rel) {
        return install(h.getLevel(), h.absolutePos(rel));
    }

    public static RuinKey install(ServerLevel level, BlockPos at) {
        Structure structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE)
                .get(SkyzerBeyond.id("ruins/seve/small"));
        var file = SchemLibrary.get("ruins/seve/small_1").orElseThrow();
        ChunkPos chunk = new ChunkPos(at);
        StructureStart start = new StructureStart(structure, chunk, 0,
                new PiecesContainer(List.of(new SchemPiece("ruins/seve/small_1", file, at, Rotation.NONE, Mirror.NONE))));
        var access = level.getChunk(chunk.x, chunk.z);
        access.setStartForStructure(structure, start);
        access.addReferenceForStructure(structure, chunk.toLong());
        RuinKey key = new RuinKey(level.dimension(), chunk);
        RuinTracker.get(level.getServer()).reset(key);
        return key;
    }

    public static void remove(GameTestHelper h, RuinKey key) {
        ServerLevel level = h.getLevel();
        Structure structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE)
                .get(SkyzerBeyond.id("ruins/seve/small"));
        level.getChunk(key.start().x, key.start().z).setStartForStructure(structure, StructureStart.INVALID_START);
        RuinTracker.get(level.getServer()).reset(key);
    }

    @GameTest(template = "empty3x3x3", batch = "m13PillageCoffre")
    public static void ouvrirUnCoffrePille(GameTestHelper h) {
        BlockPos chest = new BlockPos(1, 1, 1);
        RuinKey key = install(h, chest);
        h.setBlock(chest, Blocks.CHEST);
        ServerPlayer p = TestPlayers.join(h, "m13Pillard");
        p.setGameMode(GameType.SURVIVAL);
        BlockPos at = h.absolutePos(chest);
        ForgeHooks.onRightClickBlock(p, InteractionHand.MAIN_HAND, at,
                new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false));
        RuinTracker tracker = RuinTracker.get(h.getLevel().getServer());
        boolean pillager = RuinEvents.isPillager(tracker, key, p.getUUID());
        boolean alert = tracker.alertUntil(key) > h.getLevel().getGameTime();
        remove(h, key);
        h.assertTrue(pillager, "ouvrir le coffre n'a pas pillé la Ruine");
        h.assertTrue(alert, "pas d'alerte");
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "m13PillageEntonnoir")
    public static void entonnoirNePillePas(GameTestHelper h) {
        BlockPos chest = new BlockPos(1, 2, 1), hopper = new BlockPos(1, 1, 1);
        RuinKey key = install(h, hopper);
        h.setBlock(hopper, Blocks.HOPPER);
        h.setBlock(chest, Blocks.CHEST);
        ((ChestBlockEntity) h.getBlockEntity(chest)).setItem(0, new ItemStack(Items.DIAMOND, 3));
        h.runAfterDelay(40, () -> {
            int count = RuinTracker.get(h.getLevel().getServer()).pillagerCount(key);
            boolean moved = !((HopperBlockEntity) h.getBlockEntity(hopper)).isEmpty();
            remove(h, key);
            h.assertTrue(moved, "l'entonnoir n'a rien aspiré : test sans valeur");
            h.assertTrue(count == 0, "un entonnoir a pillé la Ruine");
            h.succeed();
        });
    }

    @GameTest(template = "empty3x3x3", batch = "m13Exploration")
    public static void entreeExplore(GameTestHelper h) {
        BlockPos inside = new BlockPos(1, 2, 1);
        RuinKey key = install(h, inside);
        ServerPlayer p = TestPlayers.join(h, "m13Eclaireur");
        p.setGameMode(GameType.SURVIVAL);
        p.tickCount = 40;
        // les joueurs d'essai n'ont pas de connexion qui les fasse « penser » : on poste le tic à la main
        MinecraftForge.EVENT_BUS.post(new TickEvent.PlayerTickEvent(TickEvent.Phase.END, p));
        boolean explored = RuinTracker.get(h.getLevel().getServer()).isExplored(key);
        remove(h, key);
        h.assertTrue(explored, "entrer n'a pas marqué la Ruine explorée");
        h.succeed();
    }

    /** Le staff pose un grand complexe dans un monde déjà créé : reconnu comme Ruine, avec son arène, et jamais deux au même endroit. */
    @GameTest(template = "empty3x3x3", batch = "m13PoseComplexe", timeoutTicks = 600)
    public static void complexePoseParLeStaff(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        var source = level.getServer().createCommandSourceStack().withLevel(level).withPosition(new Vec3(90_008, 80, 90_008));
        try {
            var commands = level.getServer().getCommands().getDispatcher();
            h.assertTrue(commands.execute("skz ruins place inconnue", source) == 0, "famille inconnue acceptée");
            h.assertTrue(commands.execute("skz ruins place seve", source) == 1, "aucun complexe posé");
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            h.fail("commande : " + e.getMessage());
        }
        var structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(SkyzerBeyond.id("ruins/seve/complex"));
        StructureStart start = null;
        for (int x = 90_008 / 16 - 6; x <= 90_008 / 16 + 6 && start == null; x++) {
            for (int z = 90_008 / 16 - 6; z <= 90_008 / 16 + 6 && start == null; z++) {
                start = level.getChunk(x, z).getStartForStructure(structure);
            }
        }
        h.assertTrue(start != null && start.isValid(), "départ de structure non inscrit");
        var box = start.getBoundingBox();
        BlockPos core = null;
        for (BlockPos p : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            if (level.getBlockState(p).is(fr.eriniumgroup.skyzer.world.guardian.GuardianContent.ARENA_CORE.get())) {
                core = p.immutable();
                break;
            }
        }
        h.assertTrue(core != null, "pas de cœur d'arène");
        h.assertTrue(RuinKey.at(level, core).isPresent(), "Ruine non reconnue");
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "m13Commande")
    public static void ruinsInfoRepond(GameTestHelper h) {
        BlockPos pos = new BlockPos(1, 1, 1);
        RuinKey key = install(h, pos);
        var server = h.getLevel().getServer();
        var source = server.createCommandSourceStack().withLevel(h.getLevel())
                .withPosition(Vec3.atCenterOf(h.absolutePos(pos)));
        try {
            int info = server.getCommands().getDispatcher().execute("skz ruins info", source);
            h.assertTrue(info == 1, "info : " + info);
            server.getCommands().getDispatcher().execute("skz ruins overlap 2", source);
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            h.fail("commande : " + e.getMessage());
        } finally {
            remove(h, key);
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void queteDeLaSeveSeCharge(GameTestHelper h) {
        try {
            Path dir = Files.createTempDirectory("skz-seve");
            String index;
            try (var in = SkyzerBeyond.class.getResourceAsStream("/defaults/skyzer_beyond/index.txt")) {
                index = new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            }
            List<String> files = new java.util.ArrayList<>(index.lines().map(String::strip)
                    .filter(l -> l.startsWith("chronicles/")).toList());
            files.add(fr.eriniumgroup.skyzer.world.WorldSetup.SAP_QUEST);
            for (String line : files) {
                Path target = dir.resolve(line.substring("chronicles/".length()));
                Files.createDirectories(target.getParent());
                try (var in = SkyzerBeyond.class.getResourceAsStream("/defaults/skyzer_beyond/" + line)) {
                    Files.write(target, in.readAllBytes());
                }
            }
            ChronicleRepository repo = new ChronicleRepository(dir);
            LoadReport report = repo.reload();
            h.assertTrue(report.errors().isEmpty() && report.warnings().isEmpty(),
                    "quête de la Sève invalide : " + report.errors() + report.warnings());
            long wanted = files.stream().filter(f -> f.contains("/quests/")).count();
            h.assertTrue(report.quests() == wanted, "quêtes : " + report.quests() + " sur " + wanted);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        h.succeed();
    }
}
