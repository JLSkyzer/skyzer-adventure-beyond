package fr.eriniumgroup.skyzer.warehouse.journal;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Côté robots : le registre des mouvements, enregistré avec les soutes.
 *
 * <p>Un chunk et la {@code SavedData} ne sont pas écrits au même instant. Après un arrêt brutal, l'un peut connaître un
 * mouvement que l'autre ignore ; sans registre, l'objet serait doublé ou perdu. À la reprise, le registre fait foi :
 * <ul>
 *   <li>il connaît un mouvement que le bloc n'a pas : le bloc le refait ({@link #missing}) ;</li>
 *   <li>le bloc a un mouvement que le registre n'a jamais connu : le bloc le défait ({@link #orphans}).</li>
 * </ul>
 */
public final class Ledger<K> {

    private final long session;
    private long next;
    /** Premier rang de cette session que le disque ne connaît pas encore. */
    private long nextOnDisk;
    /** Sessions passées : premier rang que le disque ne connaissait pas. */
    private final Map<Long, Long> past = new LinkedHashMap<>();
    private final Map<UUID, Map<OpId, Op<K>>> ops = new HashMap<>();
    private Set<OpId> onDisk = new HashSet<>();

    /** @param session tirée au hasard à chaque démarrage */
    public Ledger(long session) {
        this.session = session;
    }

    /** Relit ce que le disque savait. */
    public static <K> Ledger<K> restore(long session, Map<Long, Long> sessions, Collection<Op<K>> saved) {
        Ledger<K> l = new Ledger<>(session);
        l.past.putAll(sessions);
        l.past.remove(session);
        for (Op<K> op : saved) {
            l.ops.computeIfAbsent(op.store(), k -> new LinkedHashMap<>()).put(op.id(), op);
            l.onDisk.add(op.id());
        }
        return l;
    }

    /** À enregistrer : les sessions passées et celle-ci. */
    public Map<Long, Long> sessions() {
        Map<Long, Long> m = new LinkedHashMap<>(past);
        m.put(session, next);
        return m;
    }

    /** À enregistrer : les mouvements dont le bloc n'est pas encore sûrement sur le disque. */
    public List<Op<K>> live() {
        List<Op<K>> out = new ArrayList<>();
        ops.values().forEach(m -> out.addAll(m.values()));
        return out;
    }

    /** Le registre vient d'être écrit sur le disque, tel qu'il est maintenant. */
    public void written() {
        Set<OpId> ids = new HashSet<>();
        ops.values().forEach(m -> ids.addAll(m.keySet()));
        onDisk = ids;
        nextOnDisk = next;
    }

    public Op<K> begin(UUID store, K key, long delta) {
        Op<K> op = new Op<>(new OpId(session, next++), store, key, delta);
        ops.computeIfAbsent(store, k -> new LinkedHashMap<>()).put(op.id(), op);
        return op;
    }

    public boolean knows(OpId id) {
        return id.session() == session || id.seq() < past.getOrDefault(id.session(), 0L);
    }

    /** Mouvements à refaire dans ce bloc, du plus ancien au plus récent. */
    public List<Op<K>> missing(UUID store, StoreLog<K> log) {
        return ops.getOrDefault(store, Map.of()).values().stream().filter(o -> !log.has(o.id())).toList();
    }

    /** Mouvements à défaire dans ce bloc, du plus récent au plus ancien. */
    public List<Op<K>> orphans(StoreLog<K> log) {
        return log.newestFirst().stream().filter(o -> !knows(o.id())).toList();
    }

    /** Le bloc est sur le disque avec ces mouvements : le registre n'a plus à les retenir. */
    public boolean persisted(UUID store, Collection<OpId> ids) {
        Map<OpId, Op<K>> m = ops.get(store);
        if (m == null || !m.keySet().removeAll(Set.copyOf(ids))) {
            return false;
        }
        if (m.isEmpty()) {
            ops.remove(store);
        }
        return true;
    }

    /** Le bloc n'existe plus. */
    public boolean dropStore(UUID store) {
        return ops.remove(store) != null;
    }

    /**
     * Vrai quand le disque du registre a connu ce mouvement et ne le cite plus. Un mouvement qu'il n'a jamais connu doit
     * rester dans le bloc : après une coupure, c'est lui qui dira de le défaire.
     */
    public boolean mayForget(OpId id) {
        return (id.session() == session ? id.seq() < nextOnDisk : knows(id)) && !onDisk.contains(id) && ops.values().stream().noneMatch(m -> m.containsKey(id));
    }

    public Set<UUID> stores() {
        return Set.copyOf(ops.keySet());
    }
}
