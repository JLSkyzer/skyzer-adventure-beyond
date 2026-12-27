package fr.eriniumgroup.skyzer.warehouse.porter;

import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import fr.eriniumgroup.skyzer.warehouse.rail.Cell;
import fr.eriniumgroup.skyzer.warehouse.trip.Stop;
import fr.eriniumgroup.skyzer.warehouse.trip.Trip;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Un robot, côté serveur. Sa soute et sa tournée sont enregistrées ; son mouvement se recalcule. */
public final class Porter {

    /** Pourquoi il n'avance pas. */
    public enum Problem { NONE, FULL, NO_PATH, UNLOADED, SECOND_ROBOT, HUB_FULL }

    /** Identifiant du Garage, donc du robot. */
    public final UUID id;
    public final ResourceKey<Level> dim;
    public final Map<ItemKey, Long> cargo = new LinkedHashMap<>();
    @Nullable public Trip trip;

    public Motion motion;
    /** Dernier blocage annoncé : on ne le redit pas à chaque nouvel essai. Non sauvegardé. */
    public Problem told = Problem.NONE;
    /** Arrêt visé par le mouvement en cours : le geste se fait à la fin du mouvement. */
    @Nullable public Stop target;
    /** Objet que le bras vient de prendre : visible pendant qu'il se replie. */
    @Nullable public ItemKey held;
    public Problem problem = Problem.NONE;
    public boolean slow;
    public long retryAt;
    /** Version du réseau pour laquelle le mouvement a été calculé. */
    public long netVersion;
    /** Change à chaque nouveau mouvement : ce que les clients comparent. */
    public int serial;

    public Porter(UUID id, ResourceKey<Level> dim, Cell at, float yaw) {
        this.id = id;
        this.dim = dim;
        this.motion = Motion.still(0, new Pose(at.x() + 0.5, at.y(), at.z() + 0.5, yaw, 0, yaw, 0));
    }

    public static Cell cellOf(Pose p) {
        return new Cell(Mth.floor(p.x()), (int) Math.round(p.y()), Mth.floor(p.z()));
    }

    /** Case où finit le mouvement en cours. */
    public Cell cell() {
        return cellOf(motion.last());
    }

    public void start(Motion m) {
        motion = m;
        serial++;
    }

    public long carrying() {
        return cargo.values().stream().mapToLong(Long::longValue).sum();
    }

    public void addCargo(ItemKey key, long n) {
        cargo.merge(key, n, Long::sum);
        cargo.values().removeIf(v -> v <= 0);
    }

    public CompoundTag save(long now) {
        CompoundTag t = new CompoundTag();
        t.putUUID("Id", id);
        t.putString("Dim", dim.location().toString());
        Pose p = motion.at(now);
        Cell c = cellOf(p);
        t.putIntArray("Cell", new int[] {c.x(), c.y(), c.z()});
        t.putFloat("Yaw", Math.round(p.yaw() / 90F) * 90F);
        ListTag l = new ListTag();
        cargo.forEach((k, n) -> l.add(k.save(n)));
        t.put("Cargo", l);
        if (trip != null) {
            t.put("Trip", trip.save());
        }
        return t;
    }

    public static Porter load(CompoundTag t) {
        int[] c = t.getIntArray("Cell");
        Porter p = new Porter(t.getUUID("Id"), ResourceKey.create(Registries.DIMENSION, new ResourceLocation(t.getString("Dim"))),
                c.length == 3 ? new Cell(c[0], c[1], c[2]) : new Cell(0, 0, 0), t.getFloat("Yaw"));
        for (Tag x : t.getList("Cargo", Tag.TAG_COMPOUND)) {
            ItemKey k = ItemKey.load((CompoundTag) x);
            if (k != null) {
                p.addCargo(k, ((CompoundTag) x).getLong("Count"));
            }
        }
        if (t.contains("Trip")) {
            p.trip = Trip.load(t.getCompound("Trip"));
        }
        return p;
    }
}
