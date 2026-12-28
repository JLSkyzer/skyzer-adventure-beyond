package fr.eriniumgroup.skyzer.crew;

import java.util.Collection;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;

/** Règles pures des Équipages. */
public final class CrewRules {

    /** Plafond de retrait « sans limite ». */
    public static final long UNLIMITED = -1;

    private CrewRules() {}

    /** Droits de départ (tableau d'E3.2). Le Capitaine n'y figure pas : il a tout. */
    public static Map<CrewRank, Set<CrewRight>> defaultRights() {
        Map<CrewRank, Set<CrewRight>> m = new EnumMap<>(CrewRank.class);
        m.put(CrewRank.RECRUIT, EnumSet.of(CrewRight.OPEN, CrewRight.DEPOSIT, CrewRight.WAREHOUSE_SEE, CrewRight.WAREHOUSE_DEPOSIT));
        m.put(CrewRank.MEMBER, EnumSet.of(CrewRight.OPEN, CrewRight.BUILD, CrewRight.DEPOSIT,
                CrewRight.WAREHOUSE_SEE, CrewRight.WAREHOUSE_DEPOSIT, CrewRight.WAREHOUSE_TAKE, CrewRight.WAREHOUSE_CRAFT));
        m.put(CrewRank.SECOND, EnumSet.complementOf(EnumSet.of(CrewRight.MANAGE)));
        return m;
    }

    /** Ce qu'un membre peut encore retirer aujourd'hui, ou {@link #UNLIMITED}. */
    public static long remaining(long cap, long withdrawnToday) {
        return cap == UNLIMITED ? UNLIMITED : Math.max(0, cap - withdrawnToday);
    }

    public static boolean withinCap(long cap, long withdrawnToday, long cents) {
        long left = remaining(cap, withdrawnToday);
        return left == UNLIMITED || cents <= left;
    }

    /** Le même, sans compter ceux qui ont eux aussi cessé de venir. */
    public static Optional<CrewMember> successor(Collection<CrewMember> members, Predicate<CrewMember> present) {
        return successor(members.stream().filter(present).toList());
    }

    /** Qui peut reprendre le commandement : le Second le plus ancien, sinon l'Équipier le plus ancien. */
    public static Optional<CrewMember> successor(Collection<CrewMember> members) {
        Comparator<CrewMember> oldest = Comparator.comparingLong(CrewMember::joinedAt).thenComparing(CrewMember::id);
        Optional<CrewMember> second = members.stream().filter(m -> m.rank() == CrewRank.SECOND).min(oldest);
        return second.isPresent() ? second : members.stream().filter(m -> m.rank() == CrewRank.MEMBER).min(oldest);
    }

    /** Vrai si {@code actor} peut faire passer {@code target} au rang {@code to} : toujours en dessous de lui. */
    public static boolean canSetRank(CrewRank actor, CrewRank target, CrewRank to) {
        return actor.above(target) && actor.above(to) && to != CrewRank.CAPTAIN;
    }
}
