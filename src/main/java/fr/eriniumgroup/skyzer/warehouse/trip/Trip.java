package fr.eriniumgroup.skyzer.warehouse.trip;

import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Une tournée : tout ce qu'un robot prend, puis tout ce qu'il pose. Ses arrêts restants sont aussi les réservations : un
 * objet attendu par une tournée n'est promis à personne d'autre.
 */
public final class Trip {

    public enum Kind {
        /** Demande d'un joueur au Hub. */
        FETCH,
        /** Rangement du dépôt, ou d'une charge restée dans la soute. */
        STORE,
        /** Ce qu'un Exporteur attend. */
        EXPORT,
        /** Tri des racks, quand il n'y a rien d'autre à faire. */
        SORT
    }

    public final UUID id;
    public final Kind kind;
    /** Qui a demandé ; {@code null} pour un rangement. */
    @Nullable public final UUID player;
    public final String playerName;
    /** Ce qui a été demandé, pour l'affichage. */
    @Nullable public final ItemKey wanted;
    public final long wantedCount;
    public final List<Stop> stops;

    public Trip(UUID id, Kind kind, @Nullable UUID player, String playerName, @Nullable ItemKey wanted, long wantedCount, List<Stop> stops) {
        this.id = id;
        this.kind = kind;
        this.player = player;
        this.playerName = playerName;
        this.wanted = wanted;
        this.wantedCount = wantedCount;
        this.stops = new ArrayList<>(stops);
    }

    /** Tournée sans joueur : rangement ou tri. */
    public static Trip own(Kind kind, List<Stop> stops) {
        return new Trip(UUID.randomUUID(), kind, null, "", null, 0, stops);
    }

    /** Il a trouvé moins que prévu : il posera moins. */
    public void reducePuts(ItemKey key, long missing) {
        long left = missing;
        for (int i = stops.size() - 1; i >= 0 && left > 0; i--) {
            Stop s = stops.get(i);
            if (!s.take() && s.key().equals(key)) {
                long cut = Math.min(left, s.count());
                left -= cut;
                if (cut == s.count()) {
                    stops.remove(i);
                } else {
                    stops.set(i, s.withCount(s.count() - cut));
                }
            }
        }
    }

    /** Plus aucune destination : inutile d'aller chercher. */
    public void dropIfAimless() {
        if (stops.stream().allMatch(Stop::take)) {
            stops.clear();
        }
    }

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putUUID("Id", id);
        t.putString("Kind", kind.name());
        if (player != null) {
            t.putUUID("Player", player);
        }
        t.putString("Name", playerName);
        if (wanted != null) {
            t.put("Wanted", wanted.save(wantedCount));
        }
        ListTag l = new ListTag();
        stops.forEach(s -> l.add(s.save()));
        t.put("Stops", l);
        return t;
    }

    public static Trip load(CompoundTag t) {
        List<Stop> stops = new ArrayList<>();
        for (Tag x : t.getList("Stops", Tag.TAG_COMPOUND)) {
            Stop s = Stop.load((CompoundTag) x);
            if (s != null) {
                stops.add(s);
            }
        }
        CompoundTag w = t.getCompound("Wanted");
        return new Trip(t.getUUID("Id"), Kind.valueOf(t.getString("Kind")), t.hasUUID("Player") ? t.getUUID("Player") : null, t.getString("Name"),
                w.isEmpty() ? null : ItemKey.load(w), w.getLong("Count"), stops);
    }
}
