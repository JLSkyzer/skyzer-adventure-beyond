package fr.eriniumgroup.skyzer.chronicles.model;

import fr.eriniumgroup.skyzer.chronicles.objective.Objective;
import fr.eriniumgroup.skyzer.chronicles.objective.ObjectiveKeys;
import fr.eriniumgroup.skyzer.chronicles.objective.ObjectiveType;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

/**
 * Toutes les définitions chargées, en lecture seule, avec ce qui évite de les reparcourir : les quêtes d'un chapitre, celles
 * qui attendent une quête, celles qui visent un bloc ou une créature. Dix mille quêtes ne coûtent qu'au chargement.
 */
public final class ChronicleDefinitions {

    private final Map<String, ChapterGroup> groups;
    private final Map<String, Chapter> chapters;
    private final Map<String, Quest> quests;
    private final Map<String, String> chapterOfQuest;
    private final Map<String, RewardTable> rewardTables;

    private final Map<String, List<Quest>> ofChapter = new HashMap<>();
    private final Map<String, List<Quest>> dependants = new HashMap<>();
    private final Map<ObjectiveType, List<Quest>> ofType = new EnumMap<>(ObjectiveType.class);
    private final Map<ObjectiveType, Map<Object, List<Quest>>> ofTarget = new EnumMap<>(ObjectiveType.class);
    private final List<Chapter> orderedChapters;
    private final List<ChapterGroup> orderedGroups;
    /** Remplie à la demande : seules les quêtes commencées en ont besoin. */
    private final Map<String, List<String>> objectiveKeys = new HashMap<>();

    public ChronicleDefinitions(Map<String, ChapterGroup> groups, Map<String, Chapter> chapters, Map<String, Quest> quests,
                                Map<String, String> chapterOfQuest, Map<String, RewardTable> rewardTables) {
        this.groups = copy(groups);
        this.chapters = copy(chapters);
        this.quests = copy(quests);
        this.chapterOfQuest = copy(chapterOfQuest);
        this.rewardTables = copy(rewardTables);
        for (Quest q : this.quests.values()) {
            String chapter = this.chapterOfQuest.get(q.id());
            if (chapter != null) {
                ofChapter.computeIfAbsent(chapter, k -> new ArrayList<>()).add(q);
            }
            new LinkedHashSet<>(q.dependencies().quests()).forEach(d -> dependants.computeIfAbsent(d, k -> new ArrayList<>()).add(q));
            for (Objective o : q.objectives()) {
                append(ofType.computeIfAbsent(o.type(), k -> new ArrayList<>()), q);
                append(ofTarget.computeIfAbsent(o.type(), k -> new HashMap<>())
                        .computeIfAbsent(ObjectiveKeys.exactTarget(o), k -> new ArrayList<>()), q);
            }
        }
        // ordre d'affichage : gauche à droite, puis haut en bas
        ofChapter.values().forEach(l -> l.sort(Comparator.comparingDouble(Quest::x).thenComparingDouble(Quest::y).thenComparing(Quest::id)));
        // groupe, puis rang, puis identifiant
        orderedChapters = this.chapters.values().stream().sorted(Comparator
                .<Chapter>comparingInt(c -> this.groups.containsKey(c.group()) ? this.groups.get(c.group()).order() : Integer.MAX_VALUE)
                .thenComparing(Chapter::group).thenComparingInt(Chapter::order).thenComparing(Chapter::id)).toList();
        orderedGroups = this.groups.values().stream()
                .sorted(Comparator.comparingInt(ChapterGroup::order).thenComparing(ChapterGroup::id)).toList();
    }

    private static <V> Map<String, V> copy(Map<String, V> m) {
        return Collections.unmodifiableMap(new LinkedHashMap<>(m));
    }

    /** Une quête à deux objectifs semblables n'y figure qu'une fois (elles arrivent l'une après l'autre). */
    private static void append(List<Quest> to, Quest q) {
        if (to.isEmpty() || to.get(to.size() - 1) != q) {
            to.add(q);
        }
    }

    private static List<Quest> list(Map<?, List<Quest>> from, Object key) {
        List<Quest> found = from.get(key);
        return found == null ? List.of() : Collections.unmodifiableList(found);
    }

    public static ChronicleDefinitions empty() {
        return new ChronicleDefinitions(Map.of(), Map.of(), Map.of(), Map.of(), Map.of());
    }

    public Map<String, ChapterGroup> groups() {
        return groups;
    }

    public Map<String, Chapter> chapters() {
        return chapters;
    }

    public Map<String, Quest> quests() {
        return quests;
    }

    public Map<String, String> chapterOfQuest() {
        return chapterOfQuest;
    }

    public Map<String, RewardTable> rewardTables() {
        return rewardTables;
    }

    /** Quêtes d'un chapitre, dans l'ordre d'affichage. */
    public List<Quest> questsOfChapter(String chapterId) {
        return list(ofChapter, chapterId);
    }

    /** Quêtes qui attendent celle-ci. */
    public List<Quest> dependants(String questId) {
        return list(dependants, questId);
    }

    public List<Quest> questsWith(ObjectiveType type) {
        return list(ofType, type);
    }

    /** Quêtes dont un objectif de ce type a exactement cette cible ({@link ObjectiveKeys#exactTarget}). */
    public List<Quest> targeting(ObjectiveType type, Object target) {
        return list(ofTarget.getOrDefault(type, Map.of()), target);
    }

    /** Quêtes dont un objectif de ce type vise exactement {@code target}, ou un ensemble (étiquette) qui peut le contenir. */
    public Collection<Quest> candidates(ObjectiveType type, Object target) {
        List<Quest> exact = targeting(type, target), wide = targeting(type, ObjectiveKeys.ANY_TARGET);
        if (wide.isEmpty() || exact.isEmpty()) {
            return wide.isEmpty() ? exact : wide;
        }
        Map<String, Quest> both = new LinkedHashMap<>();
        exact.forEach(q -> both.put(q.id(), q));
        wide.forEach(q -> both.put(q.id(), q));
        return both.values();
    }

    /** Clé de chaque objectif de cette quête (voir {@link ObjectiveKeys}). */
    public List<String> objectiveKeys(Quest q) {
        return quests.get(q.id()) == q ? objectiveKeys.computeIfAbsent(q.id(), k -> ObjectiveKeys.of(q.objectives()))
                : ObjectiveKeys.of(q.objectives());
    }

    /** Chapitres dans l'ordre : groupe, puis rang, puis identifiant. */
    public List<Chapter> orderedChapters() {
        return orderedChapters;
    }

    public List<ChapterGroup> orderedGroups() {
        return orderedGroups;
    }
}
