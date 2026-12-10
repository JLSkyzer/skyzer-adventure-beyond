package fr.eriniumgroup.skyzer.codex;

import fr.eriniumgroup.skyzer.core.persistence.SkyzerData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Mémoire du Codex (SavedData « skyzer_beyond_codex ») : par joueur les fragments lus ({@code collection#index}) et les
 * collections déjà récompensées. Seules des lectures validées y entrent : la taille est bornée par les collections.
 */
public final class CodexData extends SavedData {

    public static final class Entry {
        public final Set<String> read = new LinkedHashSet<>();
        public final Set<String> rewarded = new LinkedHashSet<>();
    }

    private final Map<UUID, Entry> players = new LinkedHashMap<>();

    public static CodexData get(MinecraftServer server) {
        return SkyzerData.get(server, "skyzer_beyond_codex", CodexData::load, CodexData::new);
    }

    public Entry edit(UUID player) {
        return players.computeIfAbsent(player, k -> new Entry());
    }

    public Set<String> read(UUID player) {
        Entry e = players.get(player);
        return e == null ? Set.of() : Set.copyOf(e.read);
    }

    public Set<String> rewarded(UUID player) {
        Entry e = players.get(player);
        return e == null ? Set.of() : Set.copyOf(e.rewarded);
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        CompoundTag all = new CompoundTag();
        players.forEach((id, e) -> {
            CompoundTag p = new CompoundTag();
            p.put("Read", strings(e.read));
            p.put("Rewarded", strings(e.rewarded));
            all.put(id.toString(), p);
        });
        tag.put("Players", all);
        return tag;
    }

    private static ListTag strings(Set<String> set) {
        ListTag list = new ListTag();
        set.forEach(s -> list.add(StringTag.valueOf(s)));
        return list;
    }

    static CodexData load(CompoundTag tag) {
        CodexData data = new CodexData();
        CompoundTag all = tag.getCompound("Players");
        for (String key : all.getAllKeys()) {
            UUID id;
            try {
                id = UUID.fromString(key);
            } catch (IllegalArgumentException e) {
                continue;
            }
            CompoundTag p = all.getCompound(key);
            Entry e = data.edit(id);
            p.getList("Read", Tag.TAG_STRING).forEach(t -> e.read.add(t.getAsString()));
            p.getList("Rewarded", Tag.TAG_STRING).forEach(t -> e.rewarded.add(t.getAsString()));
        }
        return data;
    }
}
