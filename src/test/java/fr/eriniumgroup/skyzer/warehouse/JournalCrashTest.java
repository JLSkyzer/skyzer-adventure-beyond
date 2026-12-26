package fr.eriniumgroup.skyzer.warehouse;

import fr.eriniumgroup.skyzer.warehouse.journal.Ledger;
import fr.eriniumgroup.skyzer.warehouse.journal.Op;
import fr.eriniumgroup.skyzer.warehouse.journal.StoreLog;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Coupe le « serveur » n'importe où entre des sauvegardes indépendantes des blocs et du registre : aucun objet ne doit
 * apparaître ni disparaître.
 */
class JournalCrashTest {

    private static final String[] KEYS = {"fer", "or", "bois"};

    private record StoreDisk(Map<String, Long> content, List<Op<String>> log) {}

    private record LedgerDisk(Map<String, Long> cargo, Map<Long, Long> sessions, List<Op<String>> ops) {}

    private static final class Store {
        final UUID id;
        Map<String, Long> content = new HashMap<>();
        StoreLog<String> log = new StoreLog<>();
        StoreDisk disk;
        boolean loaded = true;

        Store(UUID id) {
            this.id = id;
        }

        void apply(Op<String> op) {
            content.merge(op.key(), op.delta(), Long::sum);
            assertTrue(content.get(op.key()) >= 0, "quantité négative");
        }

        void save() {
            disk = new StoreDisk(new HashMap<>(content), new ArrayList<>(log.all()));
        }
    }

    private static final class World {
        final Random r;
        final boolean journal;
        final List<Store> stores = new ArrayList<>();
        Map<String, Long> cargo = new HashMap<>();
        Ledger<String> ledger;
        LedgerDisk disk;

        World(long seed, boolean journal) {
            this.r = new Random(seed);
            this.journal = journal;
            this.ledger = new Ledger<>(r.nextLong());
            for (int i = 0; i < 3; i++) {
                Store s = new Store(new UUID(seed, i));
                for (String k : KEYS) {
                    s.content.put(k, 50L + r.nextInt(50));
                }
                s.save();
                stores.add(s);
            }
            saveLedger();
        }

        void saveLedger() {
            disk = new LedgerDisk(new HashMap<>(cargo), ledger.sessions(), ledger.live());
            ledger.written();
        }

        void load(Store s) {
            s.loaded = true;
            if (!journal) {
                return;
            }
            for (Op<String> op : ledger.orphans(s.log)) {
                s.apply(new Op<>(op.id(), op.store(), op.key(), -op.delta()));
                s.log.remove(op.id());
            }
            for (Op<String> op : ledger.missing(s.id, s.log)) {
                s.apply(op);
                s.log.add(op);
            }
        }

        void crash() {
            cargo = new HashMap<>(disk.cargo);
            ledger = Ledger.restore(r.nextLong(), disk.sessions, disk.ops);
            for (Store s : stores) {
                s.content = new HashMap<>(s.disk.content);
                s.log = new StoreLog<>();
                s.disk.log.forEach(s.log::add);
                s.loaded = false;
            }
        }

        void step() {
            Store s = stores.get(r.nextInt(3));
            if (!s.loaded) {
                if (r.nextInt(3) == 0) {
                    load(s);
                }
                return;
            }
            switch (r.nextInt(8)) {
                case 0 -> {
                    s.log.prune(ledger);
                    s.save();
                    ledger.persisted(s.id, s.log.ids());
                }
                case 1 -> saveLedger();
                default -> {
                    String k = KEYS[r.nextInt(3)];
                    boolean take = r.nextBoolean();
                    long has = take ? s.content.get(k) : cargo.getOrDefault(k, 0L);
                    if (has > 0) {
                        long n = 1 + r.nextInt((int) has);
                        Op<String> op = ledger.begin(s.id, k, take ? -n : n);
                        s.apply(op);
                        s.log.add(op);
                        cargo.merge(k, take ? n : -n, Long::sum);
                    }
                }
            }
        }

        Map<String, Long> total() {
            Map<String, Long> t = new HashMap<>();
            for (String k : KEYS) {
                t.put(k, cargo.getOrDefault(k, 0L) + stores.stream().mapToLong(s -> s.content.get(k)).sum());
            }
            return t;
        }
    }

    private static boolean play(long seed, boolean journal) {
        World w = new World(seed, journal);
        Map<String, Long> expected = w.total();
        for (int crash = 0; crash < 6; crash++) {
            int steps = w.r.nextInt(60);
            for (int i = 0; i < steps; i++) {
                w.step();
            }
            w.crash();
        }
        w.stores.stream().filter(s -> !s.loaded).forEach(w::load);
        return expected.equals(w.total());
    }

    @Test
    void aucunObjetDoubleNiPerduApresUnArretBrutal() {
        for (long seed = 0; seed < 5000; seed++) {
            assertTrue(play(seed, true), "compte faux, graine " + seed);
        }
    }

    /** Témoin : sans journal, la même épreuve doit échouer, sinon elle ne prouve rien. */
    @Test
    void sansJournalLeCompteEstFaux() {
        int wrong = 0;
        for (long seed = 0; seed < 200; seed++) {
            try {
                wrong += play(seed, false) ? 0 : 1;
            } catch (AssertionError e) {
                wrong++;
            }
        }
        assertTrue(wrong > 100, "le témoin devrait échouer souvent : " + wrong);
    }

    @Test
    void leJournalSeVide() {
        World w = new World(1, true);
        for (int i = 0; i < 500; i++) {
            w.step();
        }
        for (int i = 0; i < 2; i++) {
            for (Store s : w.stores) {
                s.log.prune(w.ledger);
                s.save();
                w.ledger.persisted(s.id, s.log.ids());
            }
            w.saveLedger();
        }
        w.stores.forEach(s -> s.log.prune(w.ledger));
        assertEquals(0, w.ledger.live().size());
        assertEquals(0, w.stores.stream().mapToInt(s -> s.log.all().size()).sum());
    }
}
