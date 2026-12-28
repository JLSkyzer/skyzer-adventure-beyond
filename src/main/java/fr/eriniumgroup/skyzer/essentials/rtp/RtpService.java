package fr.eriniumgroup.skyzer.essentials.rtp;

import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.essentials.EssentialsConfig;
import fr.eriniumgroup.skyzer.essentials.teleport.TeleportService;
import fr.eriniumgroup.skyzer.essentials.teleport.TeleportTarget;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** Recherche d'un point d'arrivée sûr : anneau, dimensions, jamais en claim ni dans un liquide. Sans bloquer le tick. */
public final class RtpService {

    private static final String KEY = "rtp";
    /** Une recherche à la fois par joueur, même ratée. */
    private static final int SEARCH_PAUSE_TICKS = 600;
    private static final Map<UUID, TeleportTarget> FOUND = new HashMap<>();
    private static final Map<UUID, Long> NEXT_SEARCH = new HashMap<>();

    private RtpService() {}

    public static CompletableFuture<Optional<TeleportTarget>> find(ServerPlayer p, ServerLevel level) {
        CompletableFuture<Optional<TeleportTarget>> out = new CompletableFuture<>();
        if (!EssentialsConfig.RTP_DIMENSIONS.get().contains(level.dimension().location().toString())) {
            out.complete(Optional.empty());
            return out;
        }
        attempt(p, level, EssentialsConfig.RTP_ATTEMPTS.get(), out);
        return out;
    }

    private static void attempt(ServerPlayer p, ServerLevel level, int left, CompletableFuture<Optional<TeleportTarget>> out) {
        if (left <= 0) {
            out.complete(Optional.empty());
            return;
        }
        BlockPos center = level.getSharedSpawnPos();
        BlockPos c = RtpSearch.candidate(level.getRandom(), center.getX(), center.getZ(), EssentialsConfig.RTP_MIN_RADIUS.get(), EssentialsConfig.RTP_MAX_RADIUS.get());
        ChunkPos cp = new ChunkPos(c);
        if (ClaimCheck.current().isClaimed(level.dimension(), cp) || !prefilter(level, c.getX(), c.getZ())) {
            attempt(p, level, left - 1, out);
            return;
        }
        level.getChunkSource().getChunkFuture(cp.x, cp.z, ChunkStatus.FULL, true).thenAcceptAsync(r -> {
            var chunk = r.left();
            if (chunk.isPresent()) {
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, c.getX(), c.getZ());
                BlockPos feet = new BlockPos(c.getX(), y, c.getZ());
                if (isSafe(level, feet)) {
                    out.complete(Optional.of(new TeleportTarget(level.dimension(), new Vec3(feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5), p.getYRot(), 0)));
                    return;
                }
            }
            attempt(p, level, left - 1, out);
        }, level.getServer());
    }

    /** Sans générer de chunk : ni océan ni rivière, ni liquide en surface. */
    private static boolean prefilter(ServerLevel level, int x, int z) {
        var gen = level.getChunkSource().getGenerator();
        var rs = level.getChunkSource().randomState();
        int y = gen.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, level, rs);
        var biome = gen.getBiomeSource().getNoiseBiome(x >> 2, y >> 2, z >> 2, rs.sampler());
        if (biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_RIVER) || biome.is(BiomeTags.IS_DEEP_OCEAN)) {
            return false;
        }
        return gen.getBaseColumn(x, z, level, rs).getBlock(y - 1).getFluidState().isEmpty();
    }

    public static boolean isSafe(ServerLevel level, BlockPos feet) {
        BlockPos below = feet.below();
        return level.getFluidState(feet).isEmpty() && level.getFluidState(below).isEmpty()
                && level.getBlockState(below).isFaceSturdy(level, below, net.minecraft.core.Direction.UP)
                && level.getBlockState(feet).getCollisionShape(level, feet).isEmpty()
                && level.getBlockState(feet.above()).getCollisionShape(level, feet.above()).isEmpty();
    }

    /** Le délai se vérifie avant la recherche, qui crée du terrain. Un point trouvé et pas encore utilisé ressert. */
    public static void run(ServerPlayer p) {
        if (!TeleportService.ready(p, KEY)) {
            return;
        }
        ServerLevel level = p.serverLevel();
        UUID id = p.getUUID();
        TeleportTarget known = FOUND.get(id);
        if (known != null && known.dim() == level.dimension() && !ClaimCheck.current().isClaimed(known.dim(), new ChunkPos(BlockPos.containing(known.pos())))) {
            leave(p, known);
            return;
        }
        long now = p.server.getTickCount();
        if (now < NEXT_SEARCH.getOrDefault(id, 0L)) {
            p.sendSystemMessage(Texts.tr("essentials.rtp.busy"));
            return;
        }
        NEXT_SEARCH.put(id, now + SEARCH_PAUSE_TICKS);
        p.sendSystemMessage(Texts.tr("essentials.rtp.searching"));
        find(p, level).thenAccept(t -> {
            if (t.isEmpty()) {
                p.sendSystemMessage(Texts.tr("essentials.rtp.failed"));
                return;
            }
            FOUND.put(id, t.get());
            if (p.isAlive() && p.connection != null) {
                leave(p, t.get());
            }
        });
    }

    private static void leave(ServerPlayer p, TeleportTarget t) {
        TeleportService.start(p, t, KEY, true, x -> {
            FOUND.remove(x.getUUID());
            return true;
        });
    }

    /** Oublie les recherches (arrêt du serveur). */
    public static void reset() {
        FOUND.clear();
        NEXT_SEARCH.clear();
    }
}
