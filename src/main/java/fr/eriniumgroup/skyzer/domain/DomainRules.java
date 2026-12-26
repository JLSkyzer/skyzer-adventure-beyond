package fr.eriniumgroup.skyzer.domain;

import net.minecraft.world.level.ChunkPos;

import javax.annotation.Nullable;
import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Set;

/** Règles pures des Domaines : prix, formes, droits. */
public final class DomainRules {

    private DomainRules() {}

    /** Prix du prochain chunk quand {@code bought} l'ont déjà été : {@code base × (1 + pas × n)}. */
    public static long price(long base, double step, int bought) {
        return Math.max(0, Math.round(base * (1 + step * Math.max(0, bought))));
    }

    /** Prix de {@code count} chunks à la suite. */
    public static long price(long base, double step, int bought, int count) {
        long total = 0;
        for (int i = 0; i < count; i++) {
            total += price(base, step, bought + i);
        }
        return total;
    }

    public static long refund(long paid, double share) {
        return Math.max(0, (long) Math.floor(paid * Math.max(0, Math.min(1, share))));
    }

    /** Noyau de 3 × 3 autour du chunk de la Balise. */
    public static Set<Long> core(int cx, int cz) {
        Set<Long> s = new LinkedHashSet<>();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                s.add(ChunkPos.asLong(cx + dx, cz + dz));
            }
        }
        return s;
    }

    /** Vrai si tous ces chunks se touchent par un côté, en partant de {@code from}. */
    public static boolean connected(Set<Long> chunks, long from) {
        if (!chunks.contains(from)) {
            return false;
        }
        Set<Long> seen = new HashSet<>();
        Deque<Long> todo = new ArrayDeque<>();
        seen.add(from);
        todo.add(from);
        while (!todo.isEmpty()) {
            long c = todo.poll();
            int x = ChunkPos.getX(c), z = ChunkPos.getZ(c);
            for (long n : new long[]{ChunkPos.asLong(x + 1, z), ChunkPos.asLong(x - 1, z), ChunkPos.asLong(x, z + 1), ChunkPos.asLong(x, z - 1)}) {
                if (chunks.contains(n) && seen.add(n)) {
                    todo.add(n);
                }
            }
        }
        return seen.size() == chunks.size();
    }

    /** Vrai si, ces chunks retirés, le Domaine reste d'un seul tenant autour de sa Balise. */
    public static boolean canRelease(Set<Long> chunks, Collection<Long> released, long beacon) {
        Set<Long> left = new HashSet<>(chunks);
        left.removeAll(released);
        return connected(left, beacon);
    }

    /**
     * Droit d'un joueur identifié.
     *
     * @param rankAllows pour un membre, ce que dit son rang
     * @param granted    autorisation nominative encore valable
     */
    public static boolean allows(Relation relation, boolean rankAllows, AccessLevel level, boolean granted) {
        if (relation == Relation.OWNER || granted) {
            return true;
        }
        return switch (level) {
            case NOBODY -> false;
            case MEMBERS -> relation == Relation.MEMBER && rankAllows;
            case ALLIES -> relation == Relation.ALLY || relation == Relation.MEMBER && rankAllows;
            case EVERYONE -> true;
        };
    }

    /** Une machine agit au nom de son lieu : chez elle, ou dans un autre Domaine du même propriétaire. */
    public static boolean machineAllowed(@Nullable DomainOwner origin, DomainOwner target) {
        return target.equals(origin);
    }
}
