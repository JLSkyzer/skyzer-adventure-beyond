package fr.eriniumgroup.skyzer.economy;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.core.persistence.SkyzerData;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.economy.journal.TransactionJournal;
import fr.eriniumgroup.skyzer.economy.journal.TxLine;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.saveddata.SavedData;

import java.time.Instant;
import java.util.*;
import java.util.function.Predicate;

/**
 * Soldes, historique (anneau de 50) et journal. Tout se passe sur le fil serveur : une opération est atomique parce
 * qu'il n'y a qu'un fil. Écrit par la sauvegarde du jeu, jamais de force (même instant que les inventaires).
 */
public final class EconomyService extends SavedData {

    public static final int HISTORY = 50;
    private static final String HANDLED = "skyzer_money_total";

    private static final class Account {
        String name;
        long cents;
        /** Compte commun (Caisse d'Équipage) : hors classements et recherches de joueurs. */
        boolean shared;
        /** Total de ce qui a changé de mains contre des objets de l'inventaire ; le même est dans le fichier du joueur. */
        long handled;
        final Deque<TxRecord> history = new ArrayDeque<>();

        Account(String name) {
            this.name = name;
        }
    }

    private final Map<UUID, Account> accounts = new HashMap<>();
    private MinecraftServer server;

    public static EconomyService get(MinecraftServer server) {
        EconomyService s = SkyzerData.getDoubled(server, "economy", EconomyService::load, EconomyService::new, EconomyService::new);
        s.server = server;
        return s;
    }

    private void requireServerThread() {
        if (server != null && !server.isSameThread()) {
            throw new IllegalStateException("EconomyService used off the server thread");
        }
    }

    private Account acct(UUID id) {
        return accounts.computeIfAbsent(id, k -> new Account(k.toString().substring(0, 8)));
    }

    public long balance(UUID id) {
        Account a = accounts.get(id);
        return a == null ? 0 : a.cents;
    }

    public String nameOf(UUID id) {
        Account a = accounts.get(id);
        return a == null ? id.toString().substring(0, 8) : a.name;
    }

    public Optional<UUID> findByName(String anyCase) {
        for (var e : accounts.entrySet()) {
            if (!e.getValue().shared && e.getValue().name.equalsIgnoreCase(anyCase)) {
                return Optional.of(e.getKey());
            }
        }
        return Optional.empty();
    }

    public Collection<String> knownNames() {
        List<String> l = new ArrayList<>();
        accounts.values().stream().filter(a -> !a.shared).forEach(a -> l.add(a.name));
        return l;
    }

    /** Ouvre (ou renomme) un compte commun. L'identifiant ne doit pas être celui d'un joueur. */
    public void openShared(UUID id, String name) {
        requireServerThread();
        Account a = accounts.computeIfAbsent(id, k -> new Account(name));
        a.name = name;
        a.shared = true;
        setDirty();
    }

    public boolean isShared(UUID id) {
        Account a = accounts.get(id);
        return a != null && a.shared;
    }

    /** Ferme un compte commun vide ; refuse s'il reste de l'argent. */
    public boolean closeShared(UUID id) {
        requireServerThread();
        Account a = accounts.get(id);
        if (a == null || !a.shared || a.cents > 0) {
            return false;
        }
        accounts.remove(id);
        setDirty();
        return true;
    }

    /** À l'entrée d'un joueur : crée le compte (solde de départ) et rafraîchit le nom. */
    public void touch(ServerPlayer p) {
        requireServerThread();
        UUID id = p.getUUID();
        boolean isNew = !accounts.containsKey(id);
        Account a = acct(id);
        reconcile(p, a, isNew);
        if (!a.name.equals(p.getGameProfile().getName())) {
            a.name = p.getGameProfile().getName();
            setDirty();
        }
        // Pseudo repris par un autre compte : l'ancien ne doit plus recevoir les virements qui lui sont adressés.
        accounts.forEach((other, x) -> {
            if (!other.equals(id) && !x.shared && x.name.equalsIgnoreCase(a.name)) {
                x.name = other.toString().substring(0, 8);
                setDirty();
            }
        });
        if (isNew) {
            setDirty();
            long start = EconomyConfig.STARTING_CENTS.get();
            if (start > 0) {
                credit(id, start, TxType.REWARD, "starting_balance");
            }
        }
    }

    /**
     * À appeler dans le même tick que tout argent gagné ({@code delta > 0}) ou payé contre des objets de l'inventaire. Le
     * fichier d'un joueur et les comptes ne sont pas écrits au même instant : ce total, présent des deux côtés, dit après un
     * arrêt brutal lequel des deux ignore un mouvement.
     */
    public void handled(ServerPlayer p, long delta) {
        requireServerThread();
        if (delta != 0) {
            Account a = acct(p.getUUID());
            a.handled += delta;
            mark(p, a.handled);
            setDirty();
        }
    }

    private static void mark(ServerPlayer p, long total) {
        CompoundTag kept = p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        kept.putLong(HANDLED, total);
        p.getPersistentData().put(Player.PERSISTED_NBT_TAG, kept);
    }

    /** L'inventaire fait foi : le compte suit ce que le fichier du joueur a retenu. */
    private void reconcile(ServerPlayer p, Account a, boolean isNew) {
        CompoundTag kept = p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        if (!kept.contains(HANDLED, Tag.TAG_LONG)) {
            if (a.handled != 0) {
                mark(p, a.handled);
            }
            return;
        }
        long diff = kept.getLong(HANDLED) - a.handled;
        if (diff == 0) {
            return;
        }
        a.handled += diff;
        setDirty();
        if (isNew) {
            return;
        }
        SkyzerBeyond.LOGGER.warn("[skyzer_beyond] account of {} brought back in line with its inventory: {} cents", p.getGameProfile().getName(), diff);
        long fix = diff > 0 ? Math.min(diff, Money.MAX_CENTS - a.cents) : Math.min(-diff, a.cents);
        if (diff > 0) {
            credit(p.getUUID(), fix, TxType.ADMIN, "recovery");
        } else {
            debit(p.getUUID(), fix, TxType.ADMIN, "recovery");
        }
    }

    private TxResult checkAmount(UUID who, long cents) {
        if (cents <= 0) {
            return TxResult.fail(balance(who), Texts.tr("economy.error.invalid_amount"));
        }
        return null;
    }

    private void record(UUID id, TxType type, long delta, String counterpart, String ref) {
        Account a = acct(id);
        a.history.addFirst(new TxRecord(System.currentTimeMillis(), type, delta, a.cents, counterpart, ref));
        while (a.history.size() > HISTORY) {
            a.history.removeLast();
        }
    }

    private TxLine.Party party(UUID id) {
        return new TxLine.Party(id, nameOf(id), balance(id));
    }

    public TxResult credit(UUID to, long cents, TxType type, String ref) {
        requireServerThread();
        TxResult bad = checkAmount(to, cents);
        if (bad != null) {
            return bad;
        }
        Account a = acct(to);
        if (a.cents > Money.MAX_CENTS - cents) {
            return TxResult.fail(a.cents, Texts.tr("economy.error.overflow"));
        }
        a.cents += cents;
        record(to, type, cents, "", ref);
        setDirty();
        TransactionJournal.log(TxLine.format(Instant.now(), type, null, party(to), cents, ref));
        return TxResult.ok(a.cents);
    }

    public TxResult debit(UUID from, long cents, TxType type, String ref) {
        requireServerThread();
        TxResult bad = checkAmount(from, cents);
        if (bad != null) {
            return bad;
        }
        Account a = acct(from);
        if (a.cents < cents) {
            return TxResult.fail(a.cents, Texts.tr("economy.error.insufficient"));
        }
        a.cents -= cents;
        record(from, type, -cents, "", ref);
        setDirty();
        TransactionJournal.log(TxLine.format(Instant.now(), type, party(from), null, cents, ref));
        return TxResult.ok(a.cents);
    }

    public TxResult destroy(UUID from, long cents, TxType type, String ref) {
        return debit(from, cents, type, ref);
    }

    public TxResult transfer(UUID from, UUID to, long cents, TxType type, String ref) {
        requireServerThread();
        if (from.equals(to)) {
            return TxResult.fail(balance(from), Texts.tr("economy.error.self"));
        }
        TxResult bad = checkAmount(from, cents);
        if (bad != null) {
            return bad;
        }
        Account a = acct(from), b = acct(to);
        if (a.cents < cents) {
            return TxResult.fail(a.cents, Texts.tr("economy.error.insufficient"));
        }
        if (b.cents > Money.MAX_CENTS - cents) {
            return TxResult.fail(a.cents, Texts.tr("economy.error.overflow"));
        }
        a.cents -= cents;
        b.cents += cents;
        record(from, type, -cents, b.name, ref);
        record(to, type, cents, a.name, ref);
        setDirty();
        TransactionJournal.log(TxLine.format(Instant.now(), type, party(from), party(to), cents, ref));
        return TxResult.ok(a.cents);
    }

    /** Plus récent d'abord, au plus {@link #HISTORY}. */
    public List<TxRecord> history(UUID id) {
        Account a = accounts.get(id);
        return a == null ? List.of() : List.copyOf(a.history);
    }

    public List<BalanceEntry> top(int n, Predicate<UUID> exclude) {
        List<BalanceEntry> l = new ArrayList<>();
        for (var e : accounts.entrySet()) {
            if (e.getValue().cents > 0 && !e.getValue().shared && !exclude.test(e.getKey())) {
                l.add(new BalanceEntry(e.getKey(), e.getValue().name, e.getValue().cents));
            }
        }
        l.sort(Comparator.comparingLong(BalanceEntry::cents).reversed().thenComparing(BalanceEntry::name));
        return l.size() > n ? new ArrayList<>(l.subList(0, n)) : l;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        for (var e : accounts.entrySet()) {
            CompoundTag c = new CompoundTag();
            c.putUUID("uuid", e.getKey());
            c.putString("name", e.getValue().name);
            c.putLong("cents", e.getValue().cents);
            c.putLong("handled", e.getValue().handled);
            if (e.getValue().shared) {
                c.putBoolean("shared", true);
            }
            ListTag h = new ListTag();
            for (TxRecord r : e.getValue().history) {
                CompoundTag t = new CompoundTag();
                t.putLong("time", r.time());
                t.putString("type", r.type().name());
                t.putLong("delta", r.delta());
                t.putLong("after", r.balanceAfter());
                t.putString("who", r.counterpart());
                t.putString("ref", r.ref());
                h.add(t);
            }
            c.put("history", h);
            list.add(c);
        }
        tag.put("accounts", list);
        return tag;
    }

    public static EconomyService load(CompoundTag tag) {
        EconomyService s = new EconomyService();
        for (Tag t : tag.getList("accounts", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            Account a = new Account(c.getString("name"));
            a.cents = Math.max(0, c.getLong("cents"));
            a.shared = c.getBoolean("shared");
            a.handled = c.getLong("handled");
            for (Tag ht : c.getList("history", Tag.TAG_COMPOUND)) {
                CompoundTag h = (CompoundTag) ht;
                try {
                    a.history.addLast(new TxRecord(h.getLong("time"), TxType.valueOf(h.getString("type")), h.getLong("delta"),
                            h.getLong("after"), h.getString("who"), h.getString("ref")));
                } catch (IllegalArgumentException ignored) {
                    // type inconnu : entrée d'historique ignorée
                }
            }
            s.accounts.put(c.getUUID("uuid"), a);
        }
        return s;
    }
}
