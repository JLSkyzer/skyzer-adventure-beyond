package fr.eriniumgroup.skyzer.space.city.quarter;

import fr.eriniumgroup.skyzer.core.persistence.SkyzerData;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * État commun de la Cité : ponts allumés, quartiers posés, repères relevés à la pose (lanternes, vagues, autel,
 * sanctuaire) et durée d'allumage des lanternes. Tout est borné par le contenu des structures.
 */
public final class CityState extends SavedData {

    public static final String NAME = "skyzer_beyond_city";
    private static final int MAX_POINTS = 256;
    private static volatile Set<String> litSnapshot = Set.of();

    private final Set<String> litBridges = new LinkedHashSet<>();
    private final Set<Quarter> placed = new LinkedHashSet<>();
    private final Map<String, List<BlockPos>> points = new LinkedHashMap<>();
    private final Map<Quarter, Long> lampsLitUntil = new EnumMap<>(Quarter.class);

    private final Map<String, Long> events = new LinkedHashMap<>();

    public static CityState get(MinecraftServer server) {
        CityState s = SkyzerData.get(server, NAME, CityState::load, CityState::new);
        litSnapshot = Set.copyOf(s.litBridges);
        return s;
    }

    /** Ponts allumés, lisible hors du fil serveur (générateur). */
    public static Set<String> litSnapshot() {
        return litSnapshot;
    }

    public static void clearSnapshot() {
        litSnapshot = Set.of();
    }

    public boolean isLit(String bridge) {
        return litBridges.contains(bridge);
    }

    public Set<String> litBridges() {
        return Set.copyOf(litBridges);
    }

    public void light(String bridge) {
        litBridges.add(bridge);
        changed();
    }

    public void unlight(String bridge) {
        litBridges.remove(bridge);
        changed();
    }

    private void changed() {
        litSnapshot = Set.copyOf(litBridges);
        setDirty();
    }

    public boolean placed(Quarter q) {
        return placed.contains(q);
    }

    public void markPlaced(Quarter q) {
        placed.add(q);
        setDirty();
    }

    /** Repères d'un quartier, par type ({@code lamp}, {@code wave}, {@code altar}, {@code sanctum}…). */
    public List<BlockPos> points(Quarter q, String type) {
        return points.getOrDefault(q.id() + ":" + type, List.of());
    }

    public void setPoints(Quarter q, String type, List<BlockPos> list) {
        points.put(q.id() + ":" + type, List.copyOf(list.subList(0, Math.min(list.size(), MAX_POINTS))));
        setDirty();
    }

    public long lampsLitUntil(Quarter q) {
        return lampsLitUntil.getOrDefault(q, 0L);
    }

    public void setLampsLitUntil(Quarter q, long until) {
        if (until <= 0) {
            lampsLitUntil.remove(q);
        } else {
            lampsLitUntil.put(q, until);
        }
        setDirty();
    }

    /** Date (tick de jeu de l'Overworld) du prochain événement {@code name}, 0 si aucune. */
    public long nextEvent(String name) {
        return events.getOrDefault(name, 0L);
    }

    public void setNextEvent(String name, long date) {
        events.put(name, date);
        setDirty();
    }

    public static CityState load(CompoundTag tag) {
        CityState s = new CityState();
        tag.getList("bridges", Tag.TAG_STRING).forEach(t -> s.litBridges.add(t.getAsString()));
        tag.getList("placed", Tag.TAG_STRING).forEach(t -> {
            Quarter q = Quarter.byId(t.getAsString());
            if (q != null) {
                s.placed.add(q);
            }
        });
        CompoundTag pts = tag.getCompound("points");
        for (String key : pts.getAllKeys()) {
            List<BlockPos> list = new ArrayList<>();
            for (long l : pts.getLongArray(key)) {
                list.add(BlockPos.of(l));
            }
            s.points.put(key, List.copyOf(list));
        }
        CompoundTag next = tag.getCompound("events");
        next.getAllKeys().forEach(k -> s.events.put(k, next.getLong(k)));
        CompoundTag lamps = tag.getCompound("lamps");
        for (Quarter q : Quarter.values()) {
            if (lamps.getLong(q.id()) > 0) {
                s.lampsLitUntil.put(q, lamps.getLong(q.id()));
            }
        }
        return s;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag bridges = new ListTag();
        litBridges.forEach(b -> bridges.add(StringTag.valueOf(b)));
        tag.put("bridges", bridges);
        ListTag done = new ListTag();
        placed.forEach(q -> done.add(StringTag.valueOf(q.id())));
        tag.put("placed", done);
        CompoundTag pts = new CompoundTag();
        points.forEach((k, v) -> pts.putLongArray(k, v.stream().mapToLong(BlockPos::asLong).toArray()));
        tag.put("points", pts);
        CompoundTag lamps = new CompoundTag();
        lampsLitUntil.forEach((q, v) -> lamps.putLong(q.id(), v));
        tag.put("lamps", lamps);
        CompoundTag next = new CompoundTag();
        events.forEach(next::putLong);
        tag.put("events", next);
        return tag;
    }
}
