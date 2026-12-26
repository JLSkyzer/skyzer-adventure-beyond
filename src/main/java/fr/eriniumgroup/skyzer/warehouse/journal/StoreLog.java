package fr.eriniumgroup.skyzer.warehouse.journal;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Côté bloc : les opérations déjà appliquées, enregistrées avec le contenu du bloc, donc toujours d'accord avec lui. */
public final class StoreLog<K> {

    private final Map<OpId, Op<K>> applied = new LinkedHashMap<>();

    public void add(Op<K> op) {
        applied.put(op.id(), op);
    }

    public void remove(OpId id) {
        applied.remove(id);
    }

    public boolean has(OpId id) {
        return applied.containsKey(id);
    }

    public Collection<Op<K>> all() {
        return List.copyOf(applied.values());
    }

    public Set<OpId> ids() {
        return Set.copyOf(applied.keySet());
    }

    /** Oublie ce que le registre n'a plus sur le disque : une reprise n'en aura plus besoin. */
    public boolean prune(Ledger<K> ledger) {
        return applied.keySet().removeIf(ledger::mayForget);
    }

    public void clear() {
        applied.clear();
    }

    /** Du plus récent au plus ancien : l'ordre pour défaire. */
    List<Op<K>> newestFirst() {
        List<Op<K>> l = new ArrayList<>(applied.values());
        java.util.Collections.reverse(l);
        return l;
    }
}
