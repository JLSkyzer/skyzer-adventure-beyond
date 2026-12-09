package fr.eriniumgroup.skyzer.protection.zone;

import fr.eriniumgroup.skyzer.core.persistence.SkyzerData;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Zones protégées (contrat §3.14), persistées dans {@code skyzer_beyond_zones} et lisibles sans serveur par les mixins. */
public final class ZoneService extends SavedData {

    private static final String NAME = "skyzer_beyond_zones";
    /** Instantané immuable par dimension, republié à chaque changement : sûr depuis les fils de génération. */
    private static volatile Map<ResourceKey<Level>, List<Zone>> snapshot = Map.of();

    private final Map<String, Zone> zones = new LinkedHashMap<>();

    public static ZoneService get(MinecraftServer server) {
        ZoneService s = SkyzerData.get(server, NAME, ZoneService::load, ZoneService::new);
        publish(s);
        return s;
    }

    private static ZoneService load(CompoundTag tag) {
        ZoneService s = new ZoneService();
        for (var t : tag.getList("Zones", 10)) {
            Zone.CODEC.parse(NbtOps.INSTANCE, t).result().ifPresent(z -> s.zones.put(z.id(), z));
        }
        publish(s);
        return s;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        for (Zone z : zones.values()) {
            Zone.CODEC.encodeStart(NbtOps.INSTANCE, z).result().ifPresent(list::add);
        }
        tag.put("Zones", list);
        return tag;
    }

    private static void publish(ZoneService s) {
        Map<ResourceKey<Level>, List<Zone>> m = new HashMap<>();
        for (Zone z : s.zones.values()) {
            m.computeIfAbsent(z.dim(), k -> new ArrayList<>()).add(z);
        }
        Map<ResourceKey<Level>, List<Zone>> frozen = new HashMap<>();
        m.forEach((k, v) -> frozen.put(k, List.copyOf(v)));
        snapshot = Map.copyOf(frozen);
    }

    public void put(Zone zone) {
        zones.put(zone.id(), zone);
        setDirty();
        publish(this);
    }

    public void remove(String id) {
        if (zones.remove(id) != null) {
            setDirty();
            publish(this);
        }
    }

    public List<Zone> all() {
        return List.copyOf(zones.values());
    }

    public Optional<Zone> at(ResourceKey<Level> dim, BlockPos pos) {
        return zones.values().stream().filter(z -> z.dim().equals(dim) && ZoneRules.contains(z.box(), pos.getX(), pos.getY(), pos.getZ())).findFirst();
    }

    public boolean isProtected(Level level, BlockPos pos) {
        return at(level.dimension(), pos).isPresent();
    }

    public boolean has(Level level, BlockPos pos, ZoneFlag flag) {
        return at(level.dimension(), pos).map(z -> z.has(flag)).orElse(false);
    }

    /** Accès sans serveur : lit l'instantané. Dimension inconnue (niveau d'un autre type) : faux. */
    public static boolean hasFlag(LevelAccessor level, BlockPos pos, ZoneFlag flag) {
        ResourceKey<Level> dim;
        if (level instanceof Level l) {
            dim = l.dimension();
        } else if (level instanceof ServerLevelAccessor sla) {
            dim = sla.getLevel().dimension();
        } else {
            return false;
        }
        for (Zone z : snapshot.getOrDefault(dim, List.of())) {
            if (z.has(flag) && ZoneRules.contains(z.box(), pos.getX(), pos.getY(), pos.getZ())) {
                return true;
            }
        }
        return false;
    }

    /** Vidage au changement de monde (tests, arrêt du serveur). */
    public static void clearSnapshot() {
        snapshot = Map.of();
    }
}
