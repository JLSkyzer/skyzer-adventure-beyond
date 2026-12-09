package fr.eriniumgroup.skyzer.essentials.sanction;

import fr.eriniumgroup.skyzer.core.persistence.SkyzerData;
import fr.eriniumgroup.skyzer.essentials.teleport.TeleportTarget;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

import java.util.*;

/** Historique complet des sanctions et joueurs figés (persistant). */
public final class SanctionService extends SavedData {

    private final List<Sanction> history = new ArrayList<>();
    private final Map<UUID, TeleportTarget> frozen = new HashMap<>();

    public static SanctionService get(MinecraftServer server) {
        return SkyzerData.get(server, "essentials_sanctions", SanctionService::load, SanctionService::new);
    }

    public Sanction add(SanctionType type, UUID target, String targetName, String staffName, String reason, long expiresAt, @Nullable String ip) {
        Sanction s = new Sanction(UUID.randomUUID(), type, target, targetName, staffName, reason, System.currentTimeMillis(), expiresAt, ip,
                type == SanctionType.MUTE || type == SanctionType.BAN || type == SanctionType.TEMPBAN);
        history.add(s);
        setDirty();
        return s;
    }

    public List<Sanction> history(UUID target) {
        List<Sanction> out = new ArrayList<>();
        for (Sanction s : history) {
            if (s.target().equals(target)) {
                out.add(s);
            }
        }
        Collections.reverse(out);
        return out;
    }

    public Optional<Sanction> activeMute(UUID target, long now) {
        for (int i = history.size() - 1; i >= 0; i--) {
            Sanction s = history.get(i);
            if (s.target().equals(target) && s.type() == SanctionType.MUTE && s.isActive(now)) {
                return Optional.of(s);
            }
        }
        return Optional.empty();
    }

    /** Lève les sanctions actives d'un type pour la cible ; rend les sanctions touchées. */
    public List<Sanction> deactivate(UUID target, SanctionType... types) {
        List<Sanction> hit = new ArrayList<>();
        List<SanctionType> ts = List.of(types);
        for (int i = 0; i < history.size(); i++) {
            Sanction s = history.get(i);
            if (s.target().equals(target) && ts.contains(s.type()) && s.active()) {
                history.set(i, s.withActive(false));
                hit.add(s);
            }
        }
        if (!hit.isEmpty()) {
            setDirty();
        }
        return hit;
    }

    public boolean isFrozen(UUID id) {
        return frozen.containsKey(id);
    }

    public Optional<TeleportTarget> frozenAt(UUID id) {
        return Optional.ofNullable(frozen.get(id));
    }

    public Map<UUID, TeleportTarget> frozenAll() {
        return Map.copyOf(frozen);
    }

    public void freeze(UUID id, TeleportTarget at) {
        frozen.put(id, at);
        setDirty();
    }

    public void unfreeze(UUID id) {
        if (frozen.remove(id) != null) {
            setDirty();
        }
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag l = new ListTag();
        history.forEach(s -> l.add(s.toTag()));
        tag.put("history", l);
        ListTag f = new ListTag();
        frozen.forEach((u, t) -> {
            CompoundTag c = new CompoundTag();
            c.putUUID("id", u);
            TeleportTarget.CODEC.encodeStart(NbtOps.INSTANCE, t).result().ifPresent(x -> c.put("at", x));
            f.add(c);
        });
        tag.put("frozen", f);
        return tag;
    }

    public static SanctionService load(CompoundTag tag) {
        SanctionService s = new SanctionService();
        for (Tag t : tag.getList("history", Tag.TAG_COMPOUND)) {
            s.history.add(Sanction.fromTag((CompoundTag) t));
        }
        for (Tag t : tag.getList("frozen", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            TeleportTarget.CODEC.parse(NbtOps.INSTANCE, c.get("at")).result().ifPresent(at -> s.frozen.put(c.getUUID("id"), at));
        }
        return s;
    }
}
