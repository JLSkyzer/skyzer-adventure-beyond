package fr.eriniumgroup.skyzer.essentials.home;

import fr.eriniumgroup.skyzer.core.persistence.SkyzerData;
import fr.eriniumgroup.skyzer.essentials.teleport.TeleportTarget;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/** Homes par joueur (SavedData : écrits par la sauvegarde du jeu seulement). */
public final class HomeData extends SavedData {

    public enum SetResult { CREATED, REPLACED, LIMIT }

    private final Map<UUID, Map<String, Home>> homes = new HashMap<>();

    public static HomeData get(MinecraftServer server) {
        return SkyzerData.get(server, "essentials_homes", HomeData::load, HomeData::new);
    }

    public List<Home> homes(UUID id) {
        return List.copyOf(homes.getOrDefault(id, Map.of()).values());
    }

    public Optional<Home> get(UUID id, String name) {
        return Optional.ofNullable(homes.getOrDefault(id, Map.of()).get(name));
    }

    public SetResult set(UUID id, Home home, int max) {
        Map<String, Home> m = homes.computeIfAbsent(id, k -> new LinkedHashMap<>());
        boolean existed = m.containsKey(home.name());
        if (!existed && m.size() >= max) {
            return SetResult.LIMIT;
        }
        m.put(home.name(), home);
        setDirty();
        return existed ? SetResult.REPLACED : SetResult.CREATED;
    }

    public boolean delete(UUID id, String name) {
        Map<String, Home> m = homes.get(id);
        if (m != null && m.remove(name) != null) {
            setDirty();
            return true;
        }
        return false;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        homes.forEach((id, m) -> m.values().forEach(h -> {
            CompoundTag c = new CompoundTag();
            c.putUUID("owner", id);
            c.putString("name", h.name());
            c.putString("dim", h.target().dim().location().toString());
            c.putDouble("x", h.target().pos().x);
            c.putDouble("y", h.target().pos().y);
            c.putDouble("z", h.target().pos().z);
            c.putFloat("yaw", h.target().yaw());
            c.putFloat("pitch", h.target().pitch());
            list.add(c);
        }));
        tag.put("homes", list);
        return tag;
    }

    public static HomeData load(CompoundTag tag) {
        HomeData d = new HomeData();
        for (Tag t : tag.getList("homes", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            ResourceLocation dim = ResourceLocation.tryParse(c.getString("dim"));
            if (dim == null) {
                continue;
            }
            TeleportTarget target = new TeleportTarget(ResourceKey.create(Registries.DIMENSION, dim),
                    new Vec3(c.getDouble("x"), c.getDouble("y"), c.getDouble("z")), c.getFloat("yaw"), c.getFloat("pitch"));
            d.homes.computeIfAbsent(c.getUUID("owner"), k -> new LinkedHashMap<>()).put(c.getString("name"), new Home(c.getString("name"), target));
        }
        return d;
    }
}
