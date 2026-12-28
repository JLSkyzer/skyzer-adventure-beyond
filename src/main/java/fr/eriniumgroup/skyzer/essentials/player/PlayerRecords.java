package fr.eriniumgroup.skyzer.essentials.player;

import fr.eriniumgroup.skyzer.core.persistence.SkyzerData;
import fr.eriniumgroup.skyzer.essentials.util.Hidden;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.*;

/** Registre des joueurs : première connexion, dernière vue, IP, temps de jeu, lieu de retour de /back. */
public final class PlayerRecords extends SavedData {

    private final Map<UUID, PlayerRecord> byId = new HashMap<>();

    public static PlayerRecords get(MinecraftServer server) {
        return SkyzerData.get(server, "essentials_players", PlayerRecords::load, PlayerRecords::new);
    }

    public Optional<PlayerRecord> byId(UUID id) {
        return Optional.ofNullable(byId.get(id));
    }

    public Optional<PlayerRecord> byName(String name) {
        for (PlayerRecord r : byId.values()) {
            if (r.name().equalsIgnoreCase(name)) {
                return Optional.of(r);
            }
        }
        return Optional.empty();
    }

    public Collection<PlayerRecord> all() {
        return List.copyOf(byId.values());
    }

    public void touch(ServerPlayer p) {
        long now = System.currentTimeMillis();
        PlayerRecord old = byId.get(p.getUUID());
        String ip = ip(p);
        if (old != null && Hidden.isHidden(p)) {
            now = old.lastSeen();
        }
        byId.put(p.getUUID(), new PlayerRecord(p.getUUID(), p.getGameProfile().getName(), old == null ? now : old.firstJoin(), now, ip,
                old == null ? 0 : old.playTicksAtLogout(), old == null ? null : old.backPos(), old == null ? 0 : old.backYaw(),
                old == null ? 0 : old.backPitch()));
        setDirty();
    }

    public void logout(ServerPlayer p) {
        PlayerRecord old = byId.get(p.getUUID());
        if (old == null) {
            touch(p);
            old = byId.get(p.getUUID());
        }
        long seen = Hidden.isHidden(p) ? old.lastSeen() : System.currentTimeMillis();
        long play = p.getStats().getValue(Stats.CUSTOM.get(Stats.PLAY_TIME));
        byId.put(p.getUUID(), new PlayerRecord(old.id(), p.getGameProfile().getName(), old.firstJoin(), seen, old.lastIp(),
                play, old.backPos(), old.backYaw(), old.backPitch()));
        setDirty();
    }

    /** Ce joueur vient de disparaître ou de réapparaître. */
    public void seenNow(UUID id) {
        PlayerRecord r = byId.get(id);
        if (r != null) {
            byId.put(id, new PlayerRecord(r.id(), r.name(), r.firstJoin(), System.currentTimeMillis(), r.lastIp(), r.playTicksAtLogout(), r.backPos(), r.backYaw(), r.backPitch()));
            setDirty();
        }
    }

    public void setBack(UUID id, GlobalPos pos, float yaw, float pitch) {
        PlayerRecord r = byId.get(id);
        if (r != null) {
            byId.put(id, r.withBack(pos, yaw, pitch));
            setDirty();
        }
    }

    private static String ip(ServerPlayer p) {
        try {
            String a = p.getIpAddress();
            return a == null ? "" : a;
        } catch (RuntimeException e) {
            return "";
        }
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        for (PlayerRecord r : byId.values()) {
            CompoundTag c = new CompoundTag();
            c.putUUID("id", r.id());
            c.putString("name", r.name());
            c.putLong("first", r.firstJoin());
            c.putLong("last", r.lastSeen());
            c.putString("ip", r.lastIp());
            c.putLong("play", r.playTicksAtLogout());
            if (r.backPos() != null) {
                GlobalPos.CODEC.encodeStart(NbtOps.INSTANCE, r.backPos()).result().ifPresent(t -> c.put("back", t));
                c.putFloat("byaw", r.backYaw());
                c.putFloat("bpitch", r.backPitch());
            }
            list.add(c);
        }
        tag.put("players", list);
        return tag;
    }

    public static PlayerRecords load(CompoundTag tag) {
        PlayerRecords s = new PlayerRecords();
        for (Tag t : tag.getList("players", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            GlobalPos back = c.contains("back") ? GlobalPos.CODEC.parse(NbtOps.INSTANCE, c.get("back")).result().orElse(null) : null;
            UUID id = c.getUUID("id");
            s.byId.put(id, new PlayerRecord(id, c.getString("name"), c.getLong("first"), c.getLong("last"), c.getString("ip"),
                    c.getLong("play"), back, c.getFloat("byaw"), c.getFloat("bpitch")));
        }
        return s;
    }
}
