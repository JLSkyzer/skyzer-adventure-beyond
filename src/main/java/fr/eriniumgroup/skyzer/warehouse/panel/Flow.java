package fr.eriniumgroup.skyzer.warehouse.panel;

import java.util.HashMap;
import java.util.Map;
import java.util.OptionalLong;

/** Ce qui entre et ce qui sort, jour par jour, sur sept jours glissants. Règle pure ; les temps sont des millisecondes réelles. */
public final class Flow<K> {

    public static final int DAYS = 7;
    public static final long DAY = 86_400_000L, HOUR = 3_600_000L;
    /** Types suivis au plus : au-delà, le moins mouvementé laisse sa place. */
    static final int MAX = 400;

    /** Entrées puis sorties de chaque jour ; la case d'un jour est {@code jour % DAYS}. */
    private final Map<K, long[]> moves = new HashMap<>();
    private long since, today;

    public Flow(long now) {
        since = now;
        today = now / DAY;
    }

    /** Efface les jours sortis de la fenêtre. */
    private void turn(long now) {
        long day = now / DAY;
        if (day <= today) {
            return; // horloge reculée : on continue sur le même jour
        }
        for (long d = Math.max(today + 1, day - DAYS + 1); d <= day; d++) {
            int i = (int) (d % DAYS);
            moves.values().forEach(m -> m[i] = m[DAYS + i] = 0);
        }
        moves.values().removeIf(m -> total(m, 0) + total(m, DAYS) == 0);
        today = day;
    }

    private static long total(long[] m, int from) {
        long n = 0;
        for (int i = from; i < from + DAYS; i++) {
            n += m[i];
        }
        return n;
    }

    public void add(K key, long delta, long now) {
        turn(now);
        if (!moves.containsKey(key) && moves.size() >= MAX) {
            moves.entrySet().stream().min(java.util.Comparator.comparingLong(e -> total(e.getValue(), 0) + total(e.getValue(), DAYS))).map(Map.Entry::getKey).ifPresent(moves::remove);
        }
        moves.computeIfAbsent(key, k -> new long[2 * DAYS])[(int) (today % DAYS) + (delta < 0 ? DAYS : 0)] += Math.abs(delta);
    }

    public long in(K key) {
        return moves.containsKey(key) ? total(moves.get(key), 0) : 0;
    }

    public long out(K key) {
        return moves.containsKey(key) ? total(moves.get(key), DAYS) : 0;
    }

    /** Durée observée : sept jours au plus, une heure au moins pour qu'un premier retrait n'annonce pas une pénurie. */
    private long span(long now) {
        return Math.max(HOUR, Math.min(now - since, now - (today - DAYS + 1) * DAY));
    }

    /** Dans combien de temps ce stock sera vide au rythme actuel ; vide s'il ne baisse pas. */
    public OptionalLong left(K key, long stock, long now) {
        turn(now);
        long loss = out(key) - in(key);
        return loss <= 0 ? OptionalLong.empty() : OptionalLong.of((long) ((double) Math.max(0, stock) * span(now) / loss));
    }

    public java.util.Set<K> keys() {
        return java.util.Collections.unmodifiableSet(moves.keySet());
    }

    long since() {
        return since;
    }

    long today() {
        return today;
    }

    long[] raw(K key) {
        return moves.get(key).clone();
    }

    void restore(long since, long today) {
        this.since = since;
        this.today = today;
        moves.clear();
    }

    void restore(K key, long[] raw) {
        if (raw.length == 2 * DAYS && moves.size() < MAX) {
            moves.put(key, raw.clone());
        }
    }
}
