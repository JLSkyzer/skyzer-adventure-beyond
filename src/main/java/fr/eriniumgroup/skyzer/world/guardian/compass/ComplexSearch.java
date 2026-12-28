package fr.eriniumgroup.skyzer.world.guardian.compass;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureCheckResult;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * Structure la plus proche, comme {@code /locate}, mais un peu à chaque tick : la recherche du jeu arrête le serveur une
 * seconde entière. Une structure ne bouge pas : le résultat est gardé par zone de départ jusqu'à l'arrêt.
 */
@Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID)
public final class ComplexSearch {

    private static final long BUDGET_NANOS = 2_000_000;
    /** Au-delà, la structure serait à des dizaines de milliers de blocs. */
    private static final int MAX_RINGS = 40;
    private static final int KEPT = 512;

    /** Même réponse pour tous les départs d'un carré de 256 blocs. */
    private record Key(ResourceKey<Level> dim, TagKey<Structure> tag, int cellX, int cellZ) {}

    private record Grid(Structure structure, RandomSpreadStructurePlacement placement) {}

    private static final Map<Key, Optional<BlockPos>> DONE = new LinkedHashMap<>();
    private static final Deque<Job> JOBS = new ArrayDeque<>();

    private ComplexSearch() {}

    /** Rend la réponse tout de suite si elle est connue, sinon quand la recherche finit. Fil du serveur. */
    public static void find(ServerLevel level, TagKey<Structure> tag, BlockPos from, int rings, Consumer<Optional<BlockPos>> then) {
        Key key = new Key(level.dimension(), tag, from.getX() >> 8, from.getZ() >> 8);
        Optional<BlockPos> known = DONE.get(key);
        if (known != null) {
            then.accept(known);
            return;
        }
        for (Job j : JOBS) {
            if (j.key.equals(key)) {
                j.waiting.add(then);
                return;
            }
        }
        Job job = new Job(key, level, from, Math.min(rings, MAX_RINGS));
        job.waiting.add(then);
        if (job.grids.isEmpty()) {
            job.finish();
        } else {
            JOBS.add(job);
        }
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || JOBS.isEmpty()) {
            return;
        }
        long until = System.nanoTime() + BUDGET_NANOS;
        Job job = JOBS.peek();
        try {
            while (System.nanoTime() < until) {
                if (job.step()) {
                    JOBS.remove(job);
                    job.finish();
                    return;
                }
            }
        } catch (RuntimeException ex) {
            SkyzerBeyond.LOGGER.error("[skyzer_beyond] structure search failed", ex);
            JOBS.remove(job);
            job.finish();
        }
    }

    @SubscribeEvent
    public static void onStopped(ServerStoppedEvent e) {
        JOBS.clear();
        DONE.clear();
    }

    /** Anneaux de cases de plus en plus larges autour du départ, une famille après l'autre. */
    private static final class Job {
        final Key key;
        final ServerLevel level;
        final BlockPos from;
        final int rings;
        final List<Grid> grids = new ArrayList<>();
        final List<Consumer<Optional<BlockPos>>> waiting = new ArrayList<>();
        int grid, ring, index;
        @Nullable BlockPos best;

        Job(Key key, ServerLevel level, BlockPos from, int rings) {
            this.key = key;
            this.level = level;
            this.from = from;
            this.rings = rings;
            var state = level.getChunkSource().getGeneratorState();
            level.registryAccess().registryOrThrow(Registries.STRUCTURE).getTag(key.tag()).ifPresent(set -> {
                for (Holder<Structure> s : set) {
                    state.getPlacementsForStructure(s).forEach(p -> {
                        if (p instanceof RandomSpreadStructurePlacement r) {
                            grids.add(new Grid(s.value(), r));
                        }
                    });
                }
            });
        }

        /** Une case ; vrai quand tout est vu. */
        boolean step() {
            Grid g = grids.get(grid);
            int side = Math.max(1, ring * 8);
            if (index >= side) {
                index = 0;
                ring++;
                double nearest = (ring - 1.0) * g.placement().spacing() * 16;
                if (ring > rings || best != null && nearest * nearest > flat(best)) {
                    ring = 0;
                    grid++;
                }
                return grid >= grids.size();
            }
            int[] d = cell(ring, index++);
            check(g, d[0], d[1]);
            return false;
        }

        private void check(Grid g, int dx, int dz) {
            RandomSpreadStructurePlacement p = g.placement();
            var source = level.getChunkSource();
            var state = source.getGeneratorState();
            ChunkPos chunk = p.getPotentialStructureChunk(state.getLevelSeed(), SectionPos.blockToSectionCoord(from.getX()) + dx * p.spacing(),
                    SectionPos.blockToSectionCoord(from.getZ()) + dz * p.spacing());
            BlockPos at = p.getLocatePos(chunk);
            if (best != null && flat(at) >= flat(best) || !p.isStructureChunk(state, chunk.x, chunk.z)) {
                return;
            }
            StructureCheckResult r = level.structureManager().checkStructurePresence(chunk, g.structure(), false);
            if (r == StructureCheckResult.START_NOT_PRESENT) {
                return;
            }
            if (r == StructureCheckResult.CHUNK_LOAD_NEEDED) {
                var access = level.getChunk(chunk.x, chunk.z, ChunkStatus.STRUCTURE_STARTS);
                var start = level.structureManager().getStartForStructure(SectionPos.bottomOf(access), g.structure(), access);
                if (start == null || !start.isValid()) {
                    return;
                }
            }
            best = at;
        }

        private double flat(BlockPos p) {
            double x = p.getX() - from.getX(), z = p.getZ() - from.getZ();
            return x * x + z * z;
        }

        void finish() {
            Optional<BlockPos> found = Optional.ofNullable(best);
            if (DONE.size() >= KEPT) {
                DONE.remove(DONE.keySet().iterator().next());
            }
            DONE.put(key, found);
            waiting.forEach(w -> w.accept(found));
        }
    }

    /** Case n° {@code i} du bord d'un carré de rayon {@code ring}. */
    static int[] cell(int ring, int i) {
        if (ring == 0) {
            return new int[]{0, 0};
        }
        int side = i / (2 * ring), k = i % (2 * ring) - ring;
        return switch (side) {
            case 0 -> new int[]{k, -ring};
            case 1 -> new int[]{ring, k};
            case 2 -> new int[]{-k, ring};
            default -> new int[]{-ring, -k};
        };
    }
}
