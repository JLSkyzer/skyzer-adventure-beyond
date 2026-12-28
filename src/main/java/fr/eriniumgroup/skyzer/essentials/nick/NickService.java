package fr.eriniumgroup.skyzer.essentials.nick;

import fr.eriniumgroup.skyzer.core.persistence.SkyzerData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.*;

/** Pseudos d'affichage (texte brut avec codes &x). */
public final class NickService extends SavedData {

    private final Map<UUID, String> nicks = new HashMap<>();

    public static NickService get(MinecraftServer server) {
        return SkyzerData.get(server, "essentials_nicks", NickService::load, NickService::new);
    }

    public Optional<String> rawNick(UUID id) {
        return Optional.ofNullable(nicks.get(id));
    }

    /** Qui porte ce surnom, couleurs et majuscules mises à part. */
    public List<UUID> holders(String plain) {
        return nicks.entrySet().stream().filter(e -> plain(e.getValue()).equalsIgnoreCase(plain)).map(Map.Entry::getKey).toList();
    }

    /** Le surnom sans ses codes de couleur. */
    public static String plain(String raw) {
        return NickFormat.parse(raw, true, true).plain();
    }

    public void set(UUID id, String raw) {
        nicks.put(id, raw);
        setDirty();
    }

    public void clear(UUID id) {
        if (nicks.remove(id) != null) {
            setDirty();
        }
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag l = new ListTag();
        nicks.forEach((id, n) -> {
            CompoundTag c = new CompoundTag();
            c.putUUID("id", id);
            c.putString("nick", n);
            l.add(c);
        });
        tag.put("nicks", l);
        return tag;
    }

    public static NickService load(CompoundTag tag) {
        NickService s = new NickService();
        for (Tag t : tag.getList("nicks", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            s.nicks.put(c.getUUID("id"), c.getString("nick"));
        }
        return s;
    }
}
