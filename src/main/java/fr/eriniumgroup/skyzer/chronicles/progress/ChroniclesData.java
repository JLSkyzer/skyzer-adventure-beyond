package fr.eriniumgroup.skyzer.chronicles.progress;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Progression des Chroniques ({@code <monde>/skyzer_beyond/chronicles.dat}). La progression d'une quête retirée des
 * définitions est conservée.
 */
public final class ChroniclesData extends SavedData {

    /** Par équipe puis par quête. */
    public final Map<UUID, Map<String, QuestProgress>> teams = new HashMap<>();
    /**
     * Par joueur puis par {@code quête@équipe} : complétions déjà réclamées. Une clé sans équipe vient d'une ancienne
     * sauvegarde.
     */
    public final Map<UUID, Map<String, Integer>> claimed = new HashMap<>();
    /** Par joueur puis par quête répétable : instant de la dernière réclamation, toutes équipes confondues. */
    public final Map<UUID, Map<String, Long>> claimedAt = new HashMap<>();
    /**
     * Par joueur puis par {@code quête@équipe} : complétions déjà acquises par l'équipe à l'arrivée du joueur. Elles ne
     * se réclament pas (E3.6).
     */
    public final Map<UUID, Map<String, Integer>> baseline = new HashMap<>();
    public final Set<UUID> starterBookGiven = new HashSet<>();
    /** Acte imposé par le staff, par équipe. */
    public final Map<UUID, Integer> actOverride = new HashMap<>();
    /** Acte ouvert par le voyage, par joueur : 2 en entrant dans le Nether, 3 en arrivant dans l'espace. */
    public final Map<UUID, Integer> reachedAct = new HashMap<>();
    /** Dernier chapitre lu, par joueur : le livre s'y rouvre. */
    public final Map<UUID, String> lastChapter = new HashMap<>();
    /** Quête suivie à l'écran, par joueur. */
    public final Map<UUID, String> followed = new HashMap<>();
    /** Quêtes finies dans une équipe quittée avant d'avoir réclamé : leurs récompenses partent au courrier. */
    public final Map<UUID, List<String>> owed = new HashMap<>();

    public static ChroniclesData load(CompoundTag tag) {
        ChroniclesData d = new ChroniclesData();
        for (Tag t : tag.getList("teams", Tag.TAG_COMPOUND)) {
            CompoundTag team = (CompoundTag) t;
            Map<String, QuestProgress> quests = new LinkedHashMap<>();
            CompoundTag q = team.getCompound("quests");
            for (String id : q.getAllKeys()) {
                quests.put(id, QuestProgress.load(q.getCompound(id)));
            }
            d.teams.put(team.getUUID("id"), quests);
        }
        loadCounts(tag, "claimed", d.claimed);
        loadCounts(tag, "baseline", d.baseline);
        for (Tag t : tag.getList("claimedAt", Tag.TAG_COMPOUND)) {
            CompoundTag player = (CompoundTag) t;
            Map<String, Long> quests = new LinkedHashMap<>();
            CompoundTag q = player.getCompound("quests");
            for (String id : q.getAllKeys()) {
                quests.put(id, q.getLong(id));
            }
            d.claimedAt.put(player.getUUID("id"), quests);
        }
        for (Tag t : tag.getList("starterBook", Tag.TAG_INT_ARRAY)) {
            d.starterBookGiven.add(NbtUtils.loadUUID(t));
        }
        for (Tag t : tag.getList("actOverride", Tag.TAG_COMPOUND)) {
            CompoundTag a = (CompoundTag) t;
            d.actOverride.put(a.getUUID("id"), a.getInt("act"));
        }
        for (Tag t : tag.getList("reachedAct", Tag.TAG_COMPOUND)) {
            CompoundTag a = (CompoundTag) t;
            d.reachedAct.put(a.getUUID("id"), a.getInt("act"));
        }
        for (Tag t : tag.getList("readers", Tag.TAG_COMPOUND)) {
            CompoundTag r = (CompoundTag) t;
            UUID id = r.getUUID("id");
            if (r.contains("chapter")) {
                d.lastChapter.put(id, r.getString("chapter"));
            }
            if (r.contains("followed")) {
                d.followed.put(id, r.getString("followed"));
            }
            List<String> owed = new ArrayList<>();
            r.getList("owed", Tag.TAG_STRING).forEach(q -> owed.add(q.getAsString()));
            if (!owed.isEmpty()) {
                d.owed.put(id, owed);
            }
        }
        return d;
    }

    private static void loadCounts(CompoundTag tag, String key, Map<UUID, Map<String, Integer>> into) {
        for (Tag t : tag.getList(key, Tag.TAG_COMPOUND)) {
            CompoundTag player = (CompoundTag) t;
            Map<String, Integer> quests = new LinkedHashMap<>();
            CompoundTag q = player.getCompound("quests");
            for (String id : q.getAllKeys()) {
                quests.put(id, q.getInt(id));
            }
            into.put(player.getUUID("id"), quests);
        }
    }

    private static void saveCounts(CompoundTag tag, String key, Map<UUID, Map<String, Integer>> from) {
        ListTag list = new ListTag();
        from.forEach((id, quests) -> {
            CompoundTag q = new CompoundTag();
            quests.forEach(q::putInt);
            CompoundTag player = new CompoundTag();
            player.putUUID("id", id);
            player.put("quests", q);
            list.add(player);
        });
        tag.put(key, list);
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag teamList = new ListTag();
        teams.forEach((id, quests) -> {
            CompoundTag q = new CompoundTag();
            quests.forEach((quest, p) -> q.put(quest, p.save()));
            CompoundTag team = new CompoundTag();
            team.putUUID("id", id);
            team.put("quests", q);
            teamList.add(team);
        });
        tag.put("teams", teamList);
        saveCounts(tag, "claimed", claimed);
        saveCounts(tag, "baseline", baseline);
        ListTag claimedAtList = new ListTag();
        claimedAt.forEach((id, quests) -> {
            CompoundTag q = new CompoundTag();
            quests.forEach(q::putLong);
            CompoundTag player = new CompoundTag();
            player.putUUID("id", id);
            player.put("quests", q);
            claimedAtList.add(player);
        });
        tag.put("claimedAt", claimedAtList);
        ListTag books = new ListTag();
        starterBookGiven.forEach(id -> books.add(NbtUtils.createUUID(id)));
        tag.put("starterBook", books);
        tag.put("actOverride", acts(actOverride));
        tag.put("reachedAct", acts(reachedAct));
        Set<UUID> known = new HashSet<>(lastChapter.keySet());
        known.addAll(followed.keySet());
        known.addAll(owed.keySet());
        ListTag readers = new ListTag();
        for (UUID id : known) {
            CompoundTag r = new CompoundTag();
            r.putUUID("id", id);
            if (lastChapter.containsKey(id)) {
                r.putString("chapter", lastChapter.get(id));
            }
            if (followed.containsKey(id)) {
                r.putString("followed", followed.get(id));
            }
            ListTag quests = new ListTag();
            owed.getOrDefault(id, List.of()).forEach(q -> quests.add(StringTag.valueOf(q)));
            r.put("owed", quests);
            readers.add(r);
        }
        tag.put("readers", readers);
        return tag;
    }

    private static ListTag acts(Map<UUID, Integer> from) {
        ListTag list = new ListTag();
        from.forEach((id, act) -> {
            CompoundTag a = new CompoundTag();
            a.putUUID("id", id);
            a.putInt("act", act);
            list.add(a);
        });
        return list;
    }
}
