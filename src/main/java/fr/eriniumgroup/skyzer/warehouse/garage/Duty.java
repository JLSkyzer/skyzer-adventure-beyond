package fr.eriniumgroup.skyzer.warehouse.garage;

import fr.eriniumgroup.skyzer.warehouse.rail.Cell;
import fr.eriniumgroup.skyzer.warehouse.trip.Trip;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;

import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.Set;

/**
 * Ce qu'on confie à un robot (S6.3).
 *
 * @param fetch demandes des joueurs et Exporteurs
 * @param store rangement
 * @param sort  tri des racks ; coupé partout, plus rien ne bouge tout seul
 * @param zone  rails devant ses racks réservés ; vide : tous les racks
 */
public record Duty(boolean fetch, boolean store, boolean sort, Set<Cell> zone) {

    public static final Duty ANY = new Duty(true, true, true, Set.of());
    /** Une zone dessinée à la main ne dépasse jamais cette taille. */
    public static final int MAX_ZONE = 4096;

    public Duty {
        zone = Set.copyOf(zone);
    }

    public boolean does(Trip.Kind kind) {
        return switch (kind) {
            case FETCH, EXPORT, SUPPLY -> fetch;
            case STORE, HARVEST -> store;
            case SORT -> sort;
        };
    }

    /** S'occupe-t-il d'un rack qu'on sert depuis l'une de ces cases ? */
    public boolean covers(Collection<Cell> access) {
        return zone.isEmpty() || access.stream().anyMatch(zone::contains);
    }

    public Duty withJobs(boolean f, boolean s, boolean t) {
        return new Duty(f, s, t, zone);
    }

    public Duty withZone(Set<Cell> cells) {
        return new Duty(fetch, store, sort, cells);
    }

    /** Ajoute ou retire des cases ; tout retirer rend le robot à tout l'Entrepôt. */
    public Duty paint(Collection<Cell> cells, boolean on) {
        Set<Cell> z = new HashSet<>(zone);
        if (on) {
            z.addAll(cells);
        } else {
            cells.forEach(z::remove);
        }
        return z.size() > MAX_ZONE ? this : withZone(z);
    }

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putBoolean("Fetch", fetch);
        t.putBoolean("Store", store);
        t.putBoolean("Sort", sort);
        t.putLongArray("Zone", zone.stream().mapToLong(c -> BlockPos.asLong(c.x(), c.y(), c.z())).toArray());
        return t;
    }

    public static Duty load(CompoundTag t) {
        if (!t.contains("Fetch")) {
            return ANY;
        }
        Set<Cell> z = new HashSet<>();
        Arrays.stream(t.getLongArray("Zone")).limit(MAX_ZONE).forEach(l -> z.add(new Cell(BlockPos.getX(l), BlockPos.getY(l), BlockPos.getZ(l))));
        return new Duty(t.getBoolean("Fetch"), t.getBoolean("Store"), !t.contains("Sort") || t.getBoolean("Sort"), z);
    }
}
