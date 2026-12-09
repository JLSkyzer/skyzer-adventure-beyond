package fr.eriniumgroup.skyzer.schem;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import java.util.ArrayList;
import java.util.List;

/** Pose précise d'un {@code .schem} : la tâche est confiée à l'ordonnanceur, qui la fait avancer à chaque fin de tick serveur. */
public final class SchemPlacer {

    private static final List<PlacementTask> ACTIVE = new ArrayList<>();

    private SchemPlacer() {}

    public static PlacementTask place(ServerLevel level, SchemFile file, BlockPos origin, PlaceSettings settings) {
        int per;
        try {
            per = SchemConfig.MAX_BLOCKS_PER_TICK.get();
        } catch (RuntimeException e) {
            per = 20_000;
        }
        return place(level, file, origin, settings, per);
    }

    public static PlacementTask place(ServerLevel level, SchemFile file, BlockPos origin, PlaceSettings settings, int maxBlocksPerTick) {
        PlacementTask t = new PlacementTask(level, file, origin, settings, maxBlocksPerTick);
        synchronized (ACTIVE) {
            ACTIVE.add(t);
        }
        return t;
    }

    /** Appelé à la fin de chaque tick serveur. */
    static void tick() {
        List<PlacementTask> copy;
        synchronized (ACTIVE) {
            if (ACTIVE.isEmpty()) {
                return;
            }
            copy = new ArrayList<>(ACTIVE);
        }
        long budget;
        try {
            budget = SchemConfig.TICKS_BUDGET_MILLIS.get() * 1_000_000L;
        } catch (RuntimeException e) {
            budget = 20_000_000L;
        }
        for (PlacementTask t : copy) {
            if (t.step(budget)) {
                synchronized (ACTIVE) {
                    ACTIVE.remove(t);
                }
            }
        }
    }

    static void clear() {
        synchronized (ACTIVE) {
            ACTIVE.clear();
        }
    }
}
