package fr.eriniumgroup.skyzer.chronicles.model;

import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Toutes les définitions chargées, en lecture seule. */
public record ChronicleDefinitions(Map<String, ChapterGroup> groups, Map<String, Chapter> chapters, Map<String, Quest> quests,
                                   Map<String, String> chapterOfQuest, Map<String, RewardTable> rewardTables) {

    public ChronicleDefinitions {
        groups = copy(groups);
        chapters = copy(chapters);
        quests = copy(quests);
        chapterOfQuest = copy(chapterOfQuest);
        rewardTables = copy(rewardTables);
    }

    private static <V> Map<String, V> copy(Map<String, V> m) {
        return Collections.unmodifiableMap(new LinkedHashMap<>(m));
    }

    public static ChronicleDefinitions empty() {
        return new ChronicleDefinitions(Map.of(), Map.of(), Map.of(), Map.of(), Map.of());
    }

    /** Quêtes d'un chapitre, dans l'ordre d'affichage (gauche à droite, puis haut en bas). */
    public List<Quest> questsOfChapter(String chapterId) {
        return quests.values().stream().filter(q -> chapterId.equals(chapterOfQuest.get(q.id())))
                .sorted(Comparator.comparingDouble(Quest::x).thenComparingDouble(Quest::y).thenComparing(Quest::id)).toList();
    }

    /** Chapitres dans l'ordre : groupe, puis rang, puis identifiant. */
    public List<Chapter> orderedChapters() {
        return chapters.values().stream().sorted(Comparator
                .<Chapter>comparingInt(c -> groups.containsKey(c.group()) ? groups.get(c.group()).order() : Integer.MAX_VALUE)
                .thenComparing(Chapter::group).thenComparingInt(Chapter::order).thenComparing(Chapter::id)).toList();
    }

    public List<ChapterGroup> orderedGroups() {
        return groups.values().stream()
                .sorted(Comparator.comparingInt(ChapterGroup::order).thenComparing(ChapterGroup::id)).toList();
    }
}
