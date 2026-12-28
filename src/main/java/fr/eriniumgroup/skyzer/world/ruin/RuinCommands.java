package fr.eriniumgroup.skyzer.world.ruin;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.core.command.SkzRoot;
import fr.eriniumgroup.skyzer.core.permission.Perms;
import fr.eriniumgroup.skyzer.core.text.Texts;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** {@code /skz ruins info|reset|overlap <rayon>|place <famille>} (staff). */
public final class RuinCommands {

    private static final int MAX_REPORTED = 10;

    private record Placed(ResourceLocation id, StructureStart start) {}

    private RuinCommands() {}

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(SkzRoot.literal().then(Commands.literal("ruins").requires(Perms.command("skz.ruins", false))
                .then(Commands.literal("info").executes(c -> info(c.getSource())))
                .then(Commands.literal("reset").executes(c -> reset(c.getSource())))
                .then(Commands.literal("place").then(Commands.argument("family", StringArgumentType.word())
                        .suggests((c, b) -> SharedSuggestionProvider.suggest(RuinLocator.FAMILIES, b))
                        .executes(c -> place(c.getSource(), StringArgumentType.getString(c, "family")))))
                .then(Commands.literal("overlap").then(Commands.argument("radius", IntegerArgumentType.integer(1, 64))
                        .executes(c -> overlap(c.getSource(), IntegerArgumentType.getInteger(c, "radius")))))));
    }

    private static int info(CommandSourceStack src) {
        ServerLevel level = src.getLevel();
        BlockPos pos = BlockPos.containing(src.getPosition());
        var key = RuinKey.at(level, pos);
        if (key.isEmpty()) {
            src.sendFailure(Texts.tr("ruins.command.none"));
            return 0;
        }
        StructureStart start = level.structureManager().getStructureWithPieceAt(pos, RuinKey.RUINS);
        String id = String.valueOf(level.registryAccess().registryOrThrow(Registries.STRUCTURE).getKey(start.getStructure()));
        RuinTracker tracker = RuinTracker.get(src.getServer());
        RuinKey ruin = key.get();
        src.sendSuccess(() -> Texts.tr("ruins.command.info", id, ruin.start().x, ruin.start().z,
                Texts.tr(tracker.isExplored(ruin) ? "ruins.command.yes" : "ruins.command.no"),
                tracker.pillagerCount(ruin)), false);
        return 1;
    }

    private static int place(CommandSourceStack src, String family) {
        if (!List.of(RuinLocator.FAMILIES).contains(family)) {
            src.sendFailure(Texts.tr("ruins.command.place.family", String.join(", ", RuinLocator.FAMILIES)));
            return 0;
        }
        var result = RuinPlacer.placeComplex(src.getLevel(), family, BlockPos.containing(src.getPosition()));
        if (result.placed().isEmpty()) {
            src.sendFailure(Texts.tr(result.refusal() == RuinPlacer.Refusal.OCCUPIED ? "ruins.command.place.occupied"
                    : "ruins.command.place.no_spot"));
            return 0;
        }
        BlockPos at = result.placed().get();
        src.sendSuccess(() -> Texts.tr("ruins.command.place.done", at.getX(), at.getY(), at.getZ()), true);
        return 1;
    }

    private static int reset(CommandSourceStack src) {
        var key = RuinKey.at(src.getLevel(), BlockPos.containing(src.getPosition()));
        if (key.isEmpty()) {
            src.sendFailure(Texts.tr("ruins.command.none"));
            return 0;
        }
        RuinTracker.get(src.getServer()).reset(key.get());
        src.sendSuccess(() -> Texts.tr("ruins.command.reset"), true);
        return 1;
    }

    /** Pièces d'une Ruine qui en recoupent une d'un autre mod, parmi les chunks en mémoire (aucun chargement). */
    private static int overlap(CommandSourceStack src, int radius) {
        ServerLevel level = src.getLevel();
        ChunkPos centre = new ChunkPos(BlockPos.containing(src.getPosition()));
        var registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        List<Placed> ruins = new ArrayList<>(), others = new ArrayList<>();
        for (int x = centre.x - radius; x <= centre.x + radius; x++) {
            for (int z = centre.z - radius; z <= centre.z + radius; z++) {
                ChunkAccess chunk = level.getChunk(x, z, ChunkStatus.STRUCTURE_STARTS, false);
                if (chunk == null) {
                    continue;
                }
                for (Map.Entry<Structure, StructureStart> e : chunk.getAllStarts().entrySet()) {
                    ResourceLocation id = registry.getKey(e.getKey());
                    if (id == null || !e.getValue().isValid()) {
                        continue;
                    }
                    if (id.getNamespace().equals(SkyzerBeyond.MOD_ID)) {
                        if (id.getPath().startsWith("ruins/")) {
                            ruins.add(new Placed(id, e.getValue()));
                        }
                    } else {
                        others.add(new Placed(id, e.getValue()));
                    }
                }
            }
        }
        int found = 0;
        for (Placed ruin : ruins) {
            for (Placed other : others) {
                if (!intersects(ruin.start(), other.start())) {
                    continue;
                }
                if (found++ < MAX_REPORTED) {
                    ChunkPos at = ruin.start().getChunkPos();
                    src.sendSuccess(() -> Texts.tr("ruins.command.overlap.pair", ruin.id().toString(),
                            other.id().toString(), at.getMiddleBlockX(), at.getMiddleBlockZ()), false);
                }
            }
        }
        int total = found;
        src.sendSuccess(() -> Texts.tr("ruins.command.overlap.total", total, ruins.size(), others.size()), false);
        return total;
    }

    /** Compare les pièces, pas les boîtes élargies par l'adaptation du terrain. */
    private static boolean intersects(StructureStart a, StructureStart b) {
        for (StructurePiece pa : a.getPieces()) {
            for (StructurePiece pb : b.getPieces()) {
                if (pa.getBoundingBox().intersects(pb.getBoundingBox())) {
                    return true;
                }
            }
        }
        return false;
    }
}
