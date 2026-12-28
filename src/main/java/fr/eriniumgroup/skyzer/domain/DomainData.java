package fr.eriniumgroup.skyzer.domain;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import net.minecraft.resources.ResourceLocation;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** {@code <monde>/skyzer_beyond/domains.dat}, gardé en double. */
final class DomainData extends SavedData {

    /** Domaine libéré par le staff, rétablissable un temps. */
    record Backup(CompoundTag domain, long at, String by) {}

    final Map<UUID, Domain> domains = new LinkedHashMap<>();
    /** Entrées illisibles : jamais perdues, à réparer à la main. */
    private final List<CompoundTag> unreadable = new ArrayList<>();
    final Map<UUID, Backup> backups = new LinkedHashMap<>();
    /** Plafonds de chunks fixés par le staff, par joueur ou par Équipage. */
    final Map<UUID, Integer> limits = new HashMap<>();
    /** Blocs protégés d'un joueur à lui rendre, chunk par chunk. */
    record Return(UUID player, ResourceLocation dim, long chunk) {}

    final Deque<Return> returns = new ArrayDeque<>();
    /** Départ des joueurs dont une Veille garde la terre : à leur retour, on leur dit qui est passé. */
    final Map<UUID, Long> left = new HashMap<>();
    /** Temps passé serveur allumé, en millisecondes : entretien, baux et sursis ne courent que là. */
    long clock;
    /** Tout a été perdu : plus rien ne se construit tant que le staff n'a pas déverrouillé. */
    boolean locked;

    static DomainData lost() {
        DomainData d = new DomainData();
        d.locked = true;
        SkyzerBeyond.LOGGER.error("[skyzer_beyond] Domains unreadable and no healthy copy: building is blocked except for staff. "
                + "Put domains.dat back in place, or run /skz domain unlock to start from scratch.");
        return d;
    }

    static DomainData load(CompoundTag tag) {
        DomainData d = new DomainData();
        d.locked = tag.getBoolean("locked");
        d.clock = tag.getLong("clock");
        for (Tag raw : tag.getList("domains", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) raw;
            Domain x = Domain.load(t);
            if (x == null) {
                SkyzerBeyond.LOGGER.error("[skyzer_beyond] Unreadable Domain kept as is: {}", t);
                d.unreadable.add(t);
            } else {
                d.domains.put(x.id(), x);
            }
        }
        for (Tag raw : tag.getList("backups", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) raw;
            CompoundTag domain = t.getCompound("domain");
            if (domain.hasUUID("id")) {
                d.backups.put(domain.getUUID("id"), new Backup(domain, t.getLong("at"), t.getString("by")));
            }
        }
        for (Tag raw : tag.getList("limits", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) raw;
            if (t.hasUUID("owner")) {
                d.limits.put(t.getUUID("owner"), t.getInt("chunks"));
            }
        }
        for (Tag raw : tag.getList("returns", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) raw;
            ResourceLocation dim = ResourceLocation.tryParse(t.getString("dim"));
            if (t.hasUUID("player") && dim != null) {
                d.returns.add(new Return(t.getUUID("player"), dim, t.getLong("chunk")));
            }
        }
        for (Tag raw : tag.getList("left", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) raw;
            if (t.hasUUID("player")) {
                d.left.put(t.getUUID("player"), t.getLong("at"));
            }
        }
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putBoolean("locked", locked);
        tag.putLong("clock", clock);
        ListTag l = new ListTag();
        domains.values().forEach(d -> l.add(d.save()));
        l.addAll(unreadable);
        tag.put("domains", l);
        ListTag b = new ListTag();
        backups.values().forEach(x -> {
            CompoundTag t = new CompoundTag();
            t.put("domain", x.domain());
            t.putLong("at", x.at());
            t.putString("by", x.by());
            b.add(t);
        });
        tag.put("backups", b);
        ListTag m = new ListTag();
        limits.forEach((owner, chunks) -> {
            CompoundTag t = new CompoundTag();
            t.putUUID("owner", owner);
            t.putInt("chunks", chunks);
            m.add(t);
        });
        tag.put("limits", m);
        ListTag r = new ListTag();
        returns.forEach(x -> {
            CompoundTag t = new CompoundTag();
            t.putUUID("player", x.player());
            t.putString("dim", x.dim().toString());
            t.putLong("chunk", x.chunk());
            r.add(t);
        });
        tag.put("returns", r);
        ListTag gone = new ListTag();
        left.forEach((player, at) -> {
            CompoundTag t = new CompoundTag();
            t.putUUID("player", player);
            t.putLong("at", at);
            gone.add(t);
        });
        tag.put("left", gone);
        return tag;
    }
}
