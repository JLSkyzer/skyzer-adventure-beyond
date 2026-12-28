package fr.eriniumgroup.skyzer.domain;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.ChunkPos;

import javax.annotation.Nullable;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Une Parcelle : un pavé de blocs dans un Domaine, louée ou vendue (E6). Modifiée par {@link DomainPlots} seulement. */
public final class Plot {

    public static final long GRACE = 7 * UpkeepRules.DAY;
    public static final long LATE_MAX = 3 * UpkeepRules.DAY;
    public static final int WEEKS_MAX = 52;

    public enum Offer { NONE, RENT, SALE }

    public enum Phase { FREE, LEASED, LENT, GRACE, SOLD }

    /** Ce que le temps réclame. */
    public enum Step { NONE, RENT_DUE, END_UNPAID, END_LEASE, GRACE_OVER }

    final UUID id;
    String name;
    final BlockPos min;
    final BlockPos max;
    /** Offre du moment : du bailleur, ou du propriétaire d'une Parcelle vendue. */
    Offer offer = Offer.NONE;
    long price;
    int weeks = 4;
    long deposit;
    @Nullable
    UUID holder;
    String holderName = "";
    boolean sold;
    /** Prêtée : ni loyer ni terme, le bailleur la reprend quand il veut. */
    boolean lent;
    /** Loyer signé : une nouvelle offre ne change pas un bail en cours. */
    long rent;
    int leaseWeeks;
    long paidUntil;
    long leaseEnd;
    long graceEnd;
    /** Caution reçue, rendue à la fin. */
    long held;
    boolean lateWarned;
    /** Prévenu que le bail touche à sa fin. */
    boolean endWarned;
    /** Le bailleur accepte que le locataire prolonge. */
    boolean renewable = true;
    final Map<UUID, String> guests = new LinkedHashMap<>();

    Plot(UUID id, String name, BlockPos a, BlockPos b) {
        this.id = id;
        this.name = name;
        this.min = new BlockPos(Math.min(a.getX(), b.getX()), Math.min(a.getY(), b.getY()), Math.min(a.getZ(), b.getZ()));
        this.max = new BlockPos(Math.max(a.getX(), b.getX()), Math.max(a.getY(), b.getY()), Math.max(a.getZ(), b.getZ()));
    }

    public UUID id() {
        return id;
    }

    public String name() {
        return name;
    }

    public BlockPos min() {
        return min;
    }

    public BlockPos max() {
        return max;
    }

    public Offer offer() {
        return offer;
    }

    public long price() {
        return price;
    }

    public int weeks() {
        return weeks;
    }

    public long deposit() {
        return deposit;
    }

    @Nullable
    public UUID holder() {
        return holder;
    }

    public String holderName() {
        return holderName;
    }

    public long rent() {
        return rent;
    }

    public long paidUntil() {
        return paidUntil;
    }

    public long leaseEnd() {
        return leaseEnd;
    }

    public long graceEnd() {
        return graceEnd;
    }

    public boolean renewable() {
        return renewable;
    }

    public Map<UUID, String> guests() {
        return Collections.unmodifiableMap(guests);
    }

    public boolean contains(BlockPos p) {
        return p.getX() >= min.getX() && p.getX() <= max.getX() && p.getY() >= min.getY() && p.getY() <= max.getY() && p.getZ() >= min.getZ() && p.getZ() <= max.getZ();
    }

    boolean overlaps(Plot o) {
        return min.getX() <= o.max.getX() && max.getX() >= o.min.getX() && min.getY() <= o.max.getY() && max.getY() >= o.min.getY()
                && min.getZ() <= o.max.getZ() && max.getZ() >= o.min.getZ();
    }

    Set<Long> chunks() {
        Set<Long> s = new HashSet<>();
        for (int x = min.getX() >> 4; x <= max.getX() >> 4; x++) {
            for (int z = min.getZ() >> 4; z <= max.getZ() >> 4; z++) {
                s.add(ChunkPos.asLong(x, z));
            }
        }
        return s;
    }

    /** Louée, en restitution ou vendue : le bailleur n'y a aucun droit. */
    public boolean held() {
        return holder != null;
    }

    public Phase phase() {
        return holder == null ? Phase.FREE : sold ? Phase.SOLD : graceEnd != 0 ? Phase.GRACE : lent ? Phase.LENT : Phase.LEASED;
    }

    /** Peut-on la prendre maintenant ? */
    public boolean open() {
        return offer != Offer.NONE && (holder == null || sold && offer == Offer.SALE);
    }

    /** À payer pour la prendre : le prix, ou la première semaine et la caution. */
    public long toSign() {
        return offer == Offer.RENT ? price + deposit : price;
    }

    /** Droits dans une Parcelle prise : son occupant et ses invités, personne d'autre. En restitution, on ne construit plus. */
    public boolean allows(UUID player, DomainAction action) {
        return player.equals(holder) && (graceEnd == 0 || action != DomainAction.BUILD) || graceEnd == 0 && guests.containsKey(player);
    }

    /** En restitution, l'occupant démonte encore ce qui est à lui. */
    public boolean mayBreak(UUID player) {
        return player.equals(holder) || allows(player, DomainAction.BUILD);
    }

    public Step next(long clock) {
        if (holder == null || sold) {
            return Step.NONE;
        }
        if (graceEnd != 0) {
            return clock >= graceEnd ? Step.GRACE_OVER : Step.NONE;
        }
        if (lent) {
            return Step.NONE;
        }
        if (clock >= leaseEnd) {
            return Step.END_LEASE;
        }
        return clock < paidUntil ? Step.NONE : clock - paidUntil >= LATE_MAX ? Step.END_UNPAID : Step.RENT_DUE;
    }

    /** Personne ne l'occupe plus. */
    void clear() {
        holder = null;
        holderName = "";
        sold = lent = false;
        rent = paidUntil = leaseEnd = graceEnd = held = 0;
        leaseWeeks = 0;
        lateWarned = endWarned = false;
        renewable = true;
        guests.clear();
    }

    CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putUUID("id", id);
        t.putString("name", name);
        t.putLong("min", min.asLong());
        t.putLong("max", max.asLong());
        t.putString("offer", offer.name());
        t.putLong("price", price);
        t.putInt("weeks", weeks);
        t.putLong("deposit", deposit);
        if (holder != null) {
            t.putUUID("holder", holder);
            t.putString("holderName", holderName);
            t.putBoolean("sold", sold);
            t.putBoolean("lent", lent);
            t.putBoolean("endWarned", endWarned);
            t.putLong("rent", rent);
            t.putInt("leaseWeeks", leaseWeeks);
            t.putLong("paidUntil", paidUntil);
            t.putLong("leaseEnd", leaseEnd);
            t.putLong("graceEnd", graceEnd);
            t.putLong("held", held);
            t.putBoolean("lateWarned", lateWarned);
            t.putBoolean("renewable", renewable);
            ListTag g = new ListTag();
            guests.forEach((p, n) -> {
                CompoundTag e = new CompoundTag();
                e.putUUID("player", p);
                e.putString("name", n);
                g.add(e);
            });
            t.put("guests", g);
        }
        return t;
    }

    @Nullable
    static Plot load(CompoundTag t) {
        if (!t.hasUUID("id") || !t.contains("min", Tag.TAG_LONG) || !t.contains("max", Tag.TAG_LONG)) {
            return null;
        }
        Plot p = new Plot(t.getUUID("id"), t.getString("name"), BlockPos.of(t.getLong("min")), BlockPos.of(t.getLong("max")));
        for (Offer o : Offer.values()) {
            if (o.name().equals(t.getString("offer"))) {
                p.offer = o;
            }
        }
        p.price = t.getLong("price");
        p.weeks = Math.max(1, t.getInt("weeks"));
        p.deposit = t.getLong("deposit");
        if (t.hasUUID("holder")) {
            p.holder = t.getUUID("holder");
            p.holderName = t.getString("holderName");
            p.sold = t.getBoolean("sold");
            p.lent = t.getBoolean("lent");
            p.endWarned = t.getBoolean("endWarned");
            p.rent = t.getLong("rent");
            p.leaseWeeks = t.getInt("leaseWeeks");
            p.paidUntil = t.getLong("paidUntil");
            p.leaseEnd = t.getLong("leaseEnd");
            p.graceEnd = t.getLong("graceEnd");
            p.held = t.getLong("held");
            p.lateWarned = t.getBoolean("lateWarned");
            p.renewable = t.getBoolean("renewable");
            for (Tag raw : t.getList("guests", Tag.TAG_COMPOUND)) {
                CompoundTag e = (CompoundTag) raw;
                if (e.hasUUID("player")) {
                    p.guests.put(e.getUUID("player"), e.getString("name"));
                }
            }
        }
        return p;
    }
}
