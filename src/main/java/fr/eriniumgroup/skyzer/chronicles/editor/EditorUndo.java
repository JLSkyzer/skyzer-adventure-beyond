package fr.eriniumgroup.skyzer.chronicles.editor;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import fr.eriniumgroup.skyzer.chronicles.ChronicleRepository;
import fr.eriniumgroup.skyzer.chronicles.model.Chapter;
import fr.eriniumgroup.skyzer.chronicles.model.ChapterGroup;
import fr.eriniumgroup.skyzer.chronicles.model.ChronicleDefinitions;
import fr.eriniumgroup.skyzer.chronicles.model.Quest;
import fr.eriniumgroup.skyzer.chronicles.model.RewardTable;
import fr.eriniumgroup.skyzer.chronicles.objective.Objective;
import fr.eriniumgroup.skyzer.chronicles.objective.ObjectiveCodecs;
import fr.eriniumgroup.skyzer.economy.reward.Reward;

import javax.annotation.Nullable;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Les derniers changements de chaque membre du staff, à défaire du plus récent au plus ancien. Oubliés à l'arrêt. */
final class EditorUndo {

    private static final int DEPTH = 20;
    private static final Map<UUID, Deque<List<Change>>> STACKS = new ConcurrentHashMap<>();

    /** Un élément avant et après ; {@code null} : il n'existait pas. */
    record Change(String kind, String id, @Nullable JsonElement before, @Nullable JsonElement after) {}

    private EditorUndo() {}

    static void clear() {
        STACKS.clear();
    }

    static int depth(UUID player) {
        Deque<List<Change>> stack = STACKS.get(player);
        return stack == null ? 0 : stack.size();
    }

    static void remember(UUID player, List<Change> changes) {
        if (!changes.isEmpty()) {
            Deque<List<Change>> stack = STACKS.computeIfAbsent(player, k -> new ArrayDeque<>());
            stack.push(changes);
            while (stack.size() > DEPTH) {
                stack.removeLast();
            }
        }
    }

    @Nullable
    static List<Change> last(UUID player) {
        Deque<List<Change>> stack = STACKS.get(player);
        return stack == null ? null : stack.peek();
    }

    static void drop(UUID player) {
        STACKS.get(player).pop();
    }

    private static <T> JsonElement json(Codec<T> codec, T value) {
        return codec.encodeStart(JsonOps.INSTANCE, value).result().orElseThrow();
    }

    /** Une quête avec son chapitre : la déplacer est aussi un changement. */
    private static JsonElement quest(ChronicleDefinitions d, Quest q) {
        JsonObject o = new JsonObject();
        o.addProperty("chapter", d.chapterOfQuest().get(q.id()));
        o.add("quest", json(Quest.CODEC, q));
        return o;
    }

    @Nullable
    static JsonElement read(ChronicleDefinitions d, String kind, String id) {
        return switch (kind) {
            case "group" -> d.groups().containsKey(id) ? json(ChapterGroup.CODEC, d.groups().get(id)) : null;
            case "chapter" -> d.chapters().containsKey(id) ? json(Chapter.CODEC, d.chapters().get(id)) : null;
            case "table" -> d.rewardTables().containsKey(id) ? json(RewardTable.CODEC, d.rewardTables().get(id)) : null;
            default -> d.quests().containsKey(id) ? quest(d, d.quests().get(id)) : null;
        };
    }

    static List<Change> diff(ChronicleDefinitions a, ChronicleDefinitions b) {
        List<Change> out = new ArrayList<>();
        compare(out, a, b, "group", a.groups(), b.groups());
        compare(out, a, b, "chapter", a.chapters(), b.chapters());
        compare(out, a, b, "table", a.rewardTables(), b.rewardTables());
        compare(out, a, b, "quest", a.quests(), b.quests());
        return out;
    }

    private static void compare(List<Change> out, ChronicleDefinitions a, ChronicleDefinitions b, String kind, Map<String, ?> before,
                                Map<String, ?> after) {
        Set<String> ids = new LinkedHashSet<>(before.keySet());
        ids.addAll(after.keySet());
        for (String id : ids) {
            // une quête non touchée est restée le même objet
            if (before.get(id) == after.get(id)
                    && (!kind.equals("quest") || a.chapterOfQuest().get(id).equals(b.chapterOfQuest().get(id)))) {
                continue;
            }
            JsonElement x = read(a, kind, id), y = read(b, kind, id);
            if (x == null || !x.equals(y)) {
                out.add(new Change(kind, id, x, y));
            }
        }
    }

    private static <T> T value(Codec<T> codec, JsonElement json) {
        return codec.parse(JsonOps.INSTANCE, json).result().orElseThrow(() -> new EditorValidation.Refusal("invalid", "undo"));
    }

    private static Quest questOf(JsonElement wrapped) {
        return value(Quest.CODEC, wrapped.getAsJsonObject().get("quest"));
    }

    /** Récompenses de l'élément tel qu'il était : elles redeviennent actives. */
    static List<Reward> rewards(@Nullable JsonElement json, String kind) {
        if (json == null) {
            return List.of();
        }
        return switch (kind) {
            case "quest" -> questOf(json).rewards();
            case "table" -> value(RewardTable.CODEC, json).entries().stream().flatMap(e -> e.rewards().stream()).toList();
            default -> List.of();
        };
    }

    /**
     * Les objectifs sans identifiant en ont reçu un à l'enregistrement et les compteurs des joueurs le portent : revenir
     * en arrière garde cet identifiant.
     */
    private static Quest keepIds(Quest before, @Nullable Quest now) {
        if (now == null) {
            return before;
        }
        List<Objective> out = new ArrayList<>(before.objectives()), left = new ArrayList<>(now.objectives());
        for (int i = 0; i < out.size(); i++) {
            Objective o = out.get(i);
            if (o.id().isPresent()) {
                continue;
            }
            Objective same = left.stream().filter(x -> x.id().isPresent() && ObjectiveCodecs.withId(o, x.id().get()).equals(x)).findFirst()
                    .orElse(i < now.objectives().size() && left.contains(now.objectives().get(i)) && now.objectives().get(i).type() == o.type()
                            ? now.objectives().get(i) : null);
            if (same != null && same.id().isPresent()) {
                left.remove(same);
                out.set(i, ObjectiveCodecs.withId(o, same.id().get()));
            }
        }
        return before.withObjectives(out);
    }

    /** Réécrit l'état d'avant ; l'appelant a vérifié que rien n'a bougé depuis, puis recharge. */
    static void write(ChronicleRepository repo, List<Change> changes) {
        ChronicleDefinitions d = repo.definitions();
        List<Change> groups = changes.stream().filter(c -> c.kind().equals("group")).toList();
        if (!groups.isEmpty()) {
            List<ChapterGroup> all = new ArrayList<>(d.orderedGroups());
            for (Change c : groups) {
                all.removeIf(g -> g.id().equals(c.id()));
                if (c.before() != null) {
                    all.add(value(ChapterGroup.CODEC, c.before()));
                }
            }
            repo.saveGroups(all);
        }
        for (Change c : changes) {
            if (c.before() == null) {
                continue;
            }
            switch (c.kind()) {
                case "chapter" -> {
                    Chapter was = value(Chapter.CODEC, c.before()), now = d.chapters().get(c.id());
                    repo.saveChapter(now == null ? was : was.withRevision(now.revision() + 1));
                }
                case "table" -> repo.saveRewardTable(value(RewardTable.CODEC, c.before()));
                case "quest" -> {
                    Quest now = d.quests().get(c.id()), was = keepIds(questOf(c.before()), now);
                    repo.saveQuest(c.before().getAsJsonObject().get("chapter").getAsString(),
                            now == null ? was : was.withRevision(now.revision() + 1));
                }
                default -> { }
            }
        }
        for (Change c : changes) {
            if (c.before() == null && c.kind().equals("quest")) {
                repo.deleteQuest(c.id());
            }
        }
        for (Change c : changes) {
            if (c.before() == null && c.kind().equals("chapter")) {
                repo.deleteChapter(c.id());
            } else if (c.before() == null && c.kind().equals("table")) {
                repo.deleteRewardTable(c.id());
            }
        }
    }
}
