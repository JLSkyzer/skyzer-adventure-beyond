package fr.eriniumgroup.skyzer.chronicles.editor;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.chronicles.ChronicleRepository;
import fr.eriniumgroup.skyzer.chronicles.ChroniclesConfig;
import fr.eriniumgroup.skyzer.chronicles.ChroniclesPermissions;
import fr.eriniumgroup.skyzer.chronicles.ChroniclesService;
import fr.eriniumgroup.skyzer.chronicles.book.BookActions;
import fr.eriniumgroup.skyzer.chronicles.book.BookJson;
import fr.eriniumgroup.skyzer.chronicles.model.Chapter;
import fr.eriniumgroup.skyzer.chronicles.model.ChapterGroup;
import fr.eriniumgroup.skyzer.chronicles.model.ChronicleDefinitions;
import fr.eriniumgroup.skyzer.chronicles.model.Dependencies;
import fr.eriniumgroup.skyzer.chronicles.model.DependencyMode;
import fr.eriniumgroup.skyzer.chronicles.model.LocalizedText;
import fr.eriniumgroup.skyzer.chronicles.model.Quest;
import fr.eriniumgroup.skyzer.chronicles.model.QuestIcon;
import fr.eriniumgroup.skyzer.chronicles.model.QuestShape;
import fr.eriniumgroup.skyzer.chronicles.model.RewardTable;
import fr.eriniumgroup.skyzer.chronicles.reward.RewardTableReward;
import fr.eriniumgroup.skyzer.chronicles.objective.CheckboxObjective;
import fr.eriniumgroup.skyzer.chronicles.objective.Objective;
import fr.eriniumgroup.skyzer.chronicles.objective.ObjectiveCodecs;
import fr.eriniumgroup.skyzer.chronicles.objective.ObjectiveKeys;
import fr.eriniumgroup.skyzer.chronicles.objective.ObjectiveType;
import fr.eriniumgroup.skyzer.economy.reward.Reward;
import fr.eriniumgroup.skyzer.economy.reward.RewardTypes;
import fr.eriniumgroup.skyzer.web.WebActionRouter;
import fr.eriniumgroup.skyzer.web.WebJson;
import fr.eriniumgroup.skyzer.web.WebNet;
import fr.eriniumgroup.skyzer.web.WebSessions;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

import javax.annotation.Nullable;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * L'éditeur des Chroniques (page {@code chronicles_editor}). Chaque action revérifie la permission, relit la saisie
 * avec les codecs stricts et contrôle la révision : une sauvegarde fondée sur une version périmée est refusée.
 * Seules les quêtes du chapitre affiché sont envoyées (un état de page est borné à 256 Kio).
 */
public final class EditorActions {

    public static final String SCREEN = "chronicles_editor";

    private static final Map<UUID, String> VIEWING = new ConcurrentHashMap<>();
    private static int sequence;

    private interface Action {
        void run(ServerPlayer p, JsonObject in, ChronicleRepository repo);
    }

    private EditorActions() {}

    public static void register() {
        WebActionRouter.registerOpen(SCREEN, (p, payload) -> open(p));
        view("init", (p, in, repo) -> push(p));
        view("chapter.open", (p, in, repo) -> {
            VIEWING.put(p.getUUID(), EditorValidation.id(in, "id"));
            push(p);
        });
        view("items.search", EditorActions::search);
        view("items.from_hand", EditorActions::fromHand);
        write("group.save", EditorActions::saveGroup);
        write("group.delete", EditorActions::deleteGroup);
        write("chapter.create", EditorActions::createChapter);
        write("chapter.save", EditorActions::saveChapter);
        write("chapter.delete", (p, in, repo) -> {
            String id = EditorValidation.id(in, "id");
            require(repo.definitions().chapters().containsKey(id), "unknown", id);
            repo.definitions().questsOfChapter(id)
                    .forEach(q -> EditorValidation.commands(p.hasPermissions(2), repo.definitions(), q.rewards()));
            repo.deleteChapter(id);
        });
        write("quest.create", EditorActions::createQuest);
        write("quest.save", EditorActions::saveQuest);
        write("quest.move", EditorActions::moveQuest);
        write("quest.delete", (p, in, repo) -> {
            String id = EditorValidation.id(in, "id");
            require(repo.definitions().quests().containsKey(id), "unknown", id);
            guardCommands(p, repo, repo.definitions().quests().get(id));
            repo.deleteQuest(id);
        });
        write("link.add", (p, in, repo) -> link(p, in, repo, true));
        write("link.remove", (p, in, repo) -> link(p, in, repo, false));
        write("link.mode", EditorActions::linkMode);
        write("table.save", EditorActions::saveTable);
        write("table.delete", (p, in, repo) -> {
            String id = EditorValidation.id(in, "id");
            require(repo.definitions().rewardTables().containsKey(id), "unknown", id);
            EditorValidation.commands(p.hasPermissions(2), repo.definitions(),
                    rewards(repo.definitions().rewardTables().get(id)));
            require(repo.definitions().quests().values().stream().flatMap(q -> q.rewards().stream())
                    .noneMatch(r -> r instanceof RewardTableReward t && t.table().equals(id)), "table_used", id);
            repo.deleteRewardTable(id);
        });
    }

    private static boolean allowed(ServerPlayer p, String action) {
        if (ChroniclesConfig.enabled() && ChroniclesPermissions.canEdit(p)) {
            return true;
        }
        SkyzerBeyond.LOGGER.warn("[Chroniques] éditeur : action {} refusée à {}", action, p.getGameProfile().getName());
        return false;
    }

    private static void view(String name, Action action) {
        WebActionRouter.register(SCREEN, name, (p, in) -> {
            if (allowed(p, name)) {
                guarded(p, () -> action.run(p, in, ChronicleRepository.get()));
            }
        });
    }

    private static void write(String name, Action action) {
        WebActionRouter.register(SCREEN, name, (p, in) -> {
            if (!allowed(p, name)) {
                return;
            }
            boolean done = guarded(p, () -> action.run(p, in, ChronicleRepository.get()));
            if (done) {
                ChronicleRepository.get().reload();
                SkyzerBeyond.LOGGER.info("[Chroniques] éditeur : {} par {}", name, p.getGameProfile().getName());
                definitionsChanged(p.server);
            }
        });
    }

    private static boolean guarded(ServerPlayer p, Runnable r) {
        try {
            r.run();
            return true;
        } catch (EditorValidation.Refusal e) {
            refuse(p, e.key, e.getMessage());
        } catch (IllegalStateException | IllegalArgumentException | java.io.UncheckedIOException e) {
            refuse(p, "write_failed", e.getMessage());
        }
        return false;
    }

    private static void refuse(ServerPlayer p, String key, String detail) {
        SkyzerBeyond.LOGGER.warn("[Chroniques] éditeur : saisie de {} refusée ({}) : {}", p.getGameProfile().getName(), key, detail);
        JsonObject message = new JsonObject();
        message.addProperty("key", "chronicles.editor." + key);
        message.addProperty("detail", detail == null ? "" : detail.length() > 300 ? detail.substring(0, 300) : detail);
        message.addProperty("seq", ++sequence);
        JsonObject patch = new JsonObject();
        patch.add("message", message);
        WebNet.patch(p, SCREEN, patch);
        // une saisie périmée : on redonne l'état courant
        if (key.equals("stale")) {
            push(p);
        }
    }

    private static void require(boolean condition, String key, String detail) {
        if (!condition) {
            throw new EditorValidation.Refusal(key, detail);
        }
    }

    /** Ouvre l'éditeur ; faux si le joueur n'en a pas le droit. */
    public static boolean open(ServerPlayer p) {
        if (!allowed(p, "open")) {
            return false;
        }
        WebNet.open(p, SCREEN, state(p), null);
        return true;
    }

    private static void push(ServerPlayer p) {
        WebNet.push(p, SCREEN, state(p));
    }

    /** Après un rechargement : éditeurs et livres ouverts reçoivent le nouvel état. */
    public static void definitionsChanged(MinecraftServer server) {
        ChroniclesService.get(server).reevaluate();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (WebSessions.current(p).filter(SCREEN::equals).isPresent() && ChroniclesPermissions.canEdit(p)) {
                push(p);
            }
        }
        BookActions.refreshAll(server);
    }

    // ---------------------------------------------------------------- état

    private static <T> JsonElement encode(Codec<T> codec, T value) {
        return codec.encodeStart(JsonOps.INSTANCE, value).result().orElseThrow();
    }

    static JsonObject state(ServerPlayer p) {
        ChronicleRepository repo = ChronicleRepository.get();
        ChronicleDefinitions defs = repo.definitions();
        String viewing = VIEWING.get(p.getUUID());
        if (viewing == null || !defs.chapters().containsKey(viewing)) {
            viewing = defs.orderedChapters().stream().findFirst().map(Chapter::id).orElse("");
            VIEWING.put(p.getUUID(), viewing);
        }
        JsonObject out = new JsonObject();
        JsonArray groups = new JsonArray();
        defs.orderedGroups().forEach(g -> groups.add(encode(ChapterGroup.CODEC, g)));
        out.add("groups", groups);
        JsonArray chapters = new JsonArray();
        for (Chapter c : defs.orderedChapters()) {
            JsonObject o = encode(Chapter.CODEC, c).getAsJsonObject();
            o.add("iconStack", BookJson.icon(c.icon()));
            o.addProperty("count", defs.questsOfChapter(c.id()).size());
            chapters.add(o);
        }
        out.add("chapters", chapters);
        out.addProperty("chapter", viewing);
        JsonObject quests = new JsonObject();
        JsonArray order = new JsonArray();
        for (Quest q : defs.questsOfChapter(viewing)) {
            JsonObject o = encode(Quest.CODEC, q).getAsJsonObject();
            o.add("iconStack", BookJson.icon(q.icon()));
            o.addProperty("example", repo.isExample("chapters/" + viewing + "/quests/" + q.id() + ".json"));
            quests.add(q.id(), o);
            order.add(q.id());
        }
        out.add("quests", quests);
        out.add("order", order);
        JsonArray all = new JsonArray();
        defs.quests().values().forEach(q -> {
            JsonObject o = new JsonObject();
            o.addProperty("id", q.id());
            o.addProperty("chapter", defs.chapterOfQuest().get(q.id()));
            o.add("title", BookJson.text(q.title()));
            all.add(o);
        });
        out.add("allQuests", all);
        JsonArray tables = new JsonArray();
        defs.rewardTables().values().forEach(t -> tables.add(encode(RewardTable.CODEC, t)));
        out.add("tables", tables);
        JsonArray broken = new JsonArray();
        repo.brokenFiles().stream().sorted().forEach(broken::add);
        out.add("broken", broken);
        JsonArray objectiveTypes = new JsonArray();
        for (ObjectiveType t : ObjectiveType.values()) {
            objectiveTypes.add(t.serializedName());
        }
        out.add("objectiveTypes", objectiveTypes);
        JsonArray rewardTypes = new JsonArray();
        RewardTypes.ids().stream().sorted().forEach(rewardTypes::add);
        out.add("rewardTypes", rewardTypes);
        JsonArray shapes = new JsonArray();
        for (QuestShape s : QuestShape.values()) {
            shapes.add(s.id());
        }
        out.add("shapes", shapes);
        out.addProperty("operator", p.hasPermissions(2));
        if (out.toString().length() > StateSize.LIMIT) {
            SkyzerBeyond.LOGGER.error("[Chroniques] éditeur : chapitre {} trop gros pour être affiché", viewing);
            out.add("quests", new JsonObject());
            out.add("order", new JsonArray());
            out.addProperty("tooBig", true);
        }
        return out;
    }

    // ---------------------------------------------------------------- recherche d'objets

    private static void search(ServerPlayer p, JsonObject in, ChronicleRepository repo) {
        String query = in.has("query") ? in.get("query").getAsString() : "";
        require(query.length() <= 64, "too_long", "query");
        int page = in.has("page") ? in.get("page").getAsInt() : 0;
        ItemSearch.Page found = ItemSearch.search(query, page);
        JsonArray items = new JsonArray();
        for (ResourceLocation id : found.ids()) {
            JsonObject o = new JsonObject();
            o.addProperty("id", id.toString());
            o.add("icon", WebJson.item(new ItemStack(ForgeRegistries.ITEMS.getValue(id))));
            items.add(o);
        }
        JsonObject search = new JsonObject();
        search.addProperty("query", query);
        search.addProperty("page", found.page());
        search.addProperty("pages", found.pages());
        search.addProperty("total", found.total());
        search.add("items", items);
        JsonObject patch = new JsonObject();
        patch.add("search", search);
        WebNet.patch(p, SCREEN, patch);
    }

    private static void fromHand(ServerPlayer p, JsonObject in, ChronicleRepository repo) {
        ItemStack held = p.getMainHandItem();
        require(!held.isEmpty(), "empty_hand", "main");
        JsonObject hand = new JsonObject();
        hand.addProperty("id", String.valueOf(ForgeRegistries.ITEMS.getKey(held.getItem())));
        hand.addProperty("nbt", held.hasTag() ? held.getTag().toString() : "");
        hand.add("icon", WebJson.item(held));
        hand.addProperty("seq", ++sequence);
        JsonObject patch = new JsonObject();
        patch.add("hand", hand);
        WebNet.patch(p, SCREEN, patch);
    }

    // ---------------------------------------------------------------- écritures

    private static void saveGroup(ServerPlayer p, JsonObject in, ChronicleRepository repo) {
        ChapterGroup g = EditorValidation.decode(ChapterGroup.CODEC, in, "group");
        EditorValidation.texts(g.title(), null);
        List<ChapterGroup> groups = new ArrayList<>(repo.definitions().orderedGroups());
        groups.removeIf(x -> x.id().equals(g.id()));
        groups.add(g);
        require(groups.size() <= 64, "too_many", "groups");
        ChronicleDefinitions d = repo.definitions();
        fits(d, new ChronicleDefinitions(with(d.groups(), g.id(), g), d.chapters(), d.quests(), d.chapterOfQuest(),
                d.rewardTables()));
        repo.saveGroups(groups);
    }

    private static void deleteGroup(ServerPlayer p, JsonObject in, ChronicleRepository repo) {
        String id = EditorValidation.id(in, "id");
        require(repo.definitions().chapters().values().stream().noneMatch(c -> c.group().equals(id)), "group_used", id);
        List<ChapterGroup> groups = new ArrayList<>(repo.definitions().orderedGroups());
        require(groups.removeIf(x -> x.id().equals(id)), "unknown", id);
        repo.saveGroups(groups);
    }

    private static QuestIcon bookIcon() {
        return new QuestIcon(new ResourceLocation("minecraft", "book"), Optional.empty());
    }

    private static void createChapter(ServerPlayer p, JsonObject in, ChronicleRepository repo) {
        String id = EditorValidation.id(in, "id");
        String group = EditorValidation.id(in, "group");
        ChronicleDefinitions defs = repo.definitions();
        require(!defs.chapters().containsKey(id) && !Files.exists(repo.root().resolve("chapters").resolve(id).resolve("chapter.json")),
                "exists", id);
        require(defs.groups().containsKey(group), "unknown", group);
        int order = defs.chapters().values().stream().filter(c -> c.group().equals(group)).mapToInt(Chapter::order).max()
                .orElse(0) + 1;
        repo.saveChapter(new Chapter(id, LocalizedText.literal("Nouveau chapitre", "New chapter"),
                LocalizedText.literal("", ""), bookIcon(), group, 0, order, false, 1));
        VIEWING.put(p.getUUID(), id);
    }

    private static void saveChapter(ServerPlayer p, JsonObject in, ChronicleRepository repo) {
        Chapter c = EditorValidation.decode(Chapter.CODEC, in, "chapter");
        Chapter stored = repo.definitions().chapters().get(c.id());
        require(stored != null, "unknown", c.id());
        require(stored.revision() == c.revision(), "stale", c.id());
        require(repo.definitions().groups().containsKey(c.group()), "unknown", c.group());
        EditorValidation.texts(c.title(), c.description());
        ChronicleDefinitions d = repo.definitions();
        fits(d, new ChronicleDefinitions(d.groups(), with(d.chapters(), c.id(), c), d.quests(), d.chapterOfQuest(),
                d.rewardTables()));
        repo.saveChapter(c.withRevision(stored.revision() + 1));
    }

    /**
     * Jamais réutilisé : un identifiant repris hériterait de la progression, des réclamations et des dépendances de la
     * quête supprimée (ou d'une quête d'un chapitre illisible).
     */
    private static String freeQuestId() {
        return "q_" + shortId();
    }

    private static String shortId() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 12);
    }

    private static <V> Map<String, V> with(Map<String, V> map, String key, V value) {
        Map<String, V> out = new LinkedHashMap<>(map);
        out.put(key, value);
        return out;
    }

    private static ChronicleDefinitions withQuest(ChronicleDefinitions d, String chapter, Quest q) {
        return new ChronicleDefinitions(d.groups(), d.chapters(), with(d.quests(), q.id(), q),
                with(d.chapterOfQuest(), q.id(), chapter), d.rewardTables());
    }

    /** Refuse une écriture qui ferait dépasser à une page la taille qu'un état peut avoir (voir {@link StateSize}). */
    private static void fits(ChronicleDefinitions before, ChronicleDefinitions after) {
        for (String chapter : after.chapters().keySet()) {
            int size = StateSize.of(after, chapter);
            require(size <= StateSize.LIMIT || size <= StateSize.of(before, chapter), "too_big", chapter);
        }
    }

    private static void guardCommands(ServerPlayer p, ChronicleRepository repo, Quest q) {
        EditorValidation.commands(p.hasPermissions(2), repo.definitions(), q.rewards());
    }

    /**
     * Donne un identifiant aux objectifs qui n'en ont pas (le compteur ne dépend alors plus ni du rang ni de la cible)
     * et fait suivre la progression des équipes.
     */
    private static Quest identify(ServerPlayer p, Quest stored, Quest q) {
        List<String> oldKeys = ObjectiveKeys.of(stored.objectives());
        List<String> newKeys = ObjectiveKeys.of(q.objectives());
        List<Objective> objectives = new ArrayList<>(q.objectives());
        Map<String, String> renamed = new LinkedHashMap<>();
        boolean[] used = new boolean[oldKeys.size()];
        for (int i = 0; i < objectives.size(); i++) {
            Objective o = objectives.get(i);
            if (o.id().isPresent()) {
                continue;
            }
            int from = -1;
            for (int j = 0; j < oldKeys.size() && from < 0; j++) {
                if (!used[j] && stored.objectives().get(j).equals(o)) {
                    from = j;
                }
            }
            if (from < 0) {
                int same = oldKeys.indexOf(newKeys.get(i));
                from = same >= 0 && !used[same] && stored.objectives().get(same).id().isEmpty() ? same : -1;
            }
            String id = "o_" + shortId();
            objectives.set(i, ObjectiveCodecs.withId(o, id));
            if (from >= 0) {
                used[from] = true;
                renamed.put(oldKeys.get(from), id);
            }
        }
        ChroniclesService.get(p.server).renameObjectives(stored.id(), renamed);
        return q.withObjectives(objectives);
    }

    private static double number(JsonObject in, String field) {
        require(in.has(field) && in.get(field).isJsonPrimitive() && in.getAsJsonPrimitive(field).isNumber(), "invalid", field);
        double v = in.get(field).getAsDouble();
        require(Double.isFinite(v) && Math.abs(v) <= 10_000, "invalid", field);
        return v;
    }

    private static void createQuest(ServerPlayer p, JsonObject in, ChronicleRepository repo) {
        String chapter = EditorValidation.id(in, "chapter");
        require(repo.definitions().chapters().containsKey(chapter), "unknown", chapter);
        require(repo.definitions().questsOfChapter(chapter).size() < ChroniclesConfig.BOOK_PAGE_SIZE.get(), "too_many", chapter);
        Quest created = new Quest(freeQuestId(), LocalizedText.literal("Nouvelle quête", "New quest"),
                LocalizedText.literal("", ""), bookIcon(), QuestShape.SQUARE, 1f, Quest.DEFAULT_COLOR, Quest.DEFAULT_BORDER,
                number(in, "x"), number(in, "y"), Dependencies.NONE, false, false, false, 0, 0,
                List.of(new CheckboxObjective(Optional.of("o_" + shortId()), Optional.empty())), List.of(), 1);
        fits(repo.definitions(), withQuest(repo.definitions(), chapter, created));
        repo.saveQuest(chapter, created);
        VIEWING.put(p.getUUID(), chapter);
    }

    private static void saveQuest(ServerPlayer p, JsonObject in, ChronicleRepository repo) {
        String chapter = EditorValidation.id(in, "chapter");
        Quest q = EditorValidation.decode(Quest.CODEC, in, "quest");
        ChronicleDefinitions defs = repo.definitions();
        Quest stored = defs.quests().get(q.id());
        require(stored != null && chapter.equals(defs.chapterOfQuest().get(q.id())), "unknown", q.id());
        require(stored.revision() == q.revision(), "stale", q.id());
        EditorValidation.quest(defs, q);
        EditorValidation.commands(p.hasPermissions(2), defs, stored.rewards(), q.rewards());
        fits(defs, withQuest(defs, chapter, q));
        repo.saveQuest(chapter, identify(p, stored, q).withRevision(stored.revision() + 1));
    }

    private static void moveQuest(ServerPlayer p, JsonObject in, ChronicleRepository repo) {
        String id = EditorValidation.id(in, "id");
        Quest q = repo.definitions().quests().get(id);
        require(q != null, "unknown", id);
        require(number(in, "revision") == q.revision(), "stale", id);
        guardCommands(p, repo, q);
        repo.saveQuest(repo.definitions().chapterOfQuest().get(id),
                q.withPosition(number(in, "x"), number(in, "y")).withRevision(q.revision() + 1));
    }

    private static void saveWithDependencies(ChronicleRepository repo, Quest q, Dependencies d) {
        repo.saveQuest(repo.definitions().chapterOfQuest().get(q.id()), q.withDependencies(d).withRevision(q.revision() + 1));
    }

    /** {@code from} dépend de {@code to}. */
    private static void link(ServerPlayer p, JsonObject in, ChronicleRepository repo, boolean add) {
        String from = EditorValidation.id(in, "from");
        String to = EditorValidation.id(in, "to");
        Quest q = repo.definitions().quests().get(from);
        require(q != null, "unknown", from);
        guardCommands(p, repo, q);
        List<String> deps = new ArrayList<>(q.dependencies().quests());
        if (add) {
            require(repo.definitions().quests().containsKey(to), "unknown", to);
            require(!from.equals(to), "cycle", from);
            require(!deps.contains(to), "exists", to);
            require(deps.size() < Dependencies.MAX, "too_many", from);
            deps.add(to);
        } else {
            require(deps.remove(to), "unknown", to);
        }
        Dependencies d = new Dependencies(q.dependencies().mode(), deps);
        if (add) {
            EditorValidation.cycle(repo.definitions(), q.withDependencies(d));
        }
        saveWithDependencies(repo, q, d);
    }

    private static void linkMode(ServerPlayer p, JsonObject in, ChronicleRepository repo) {
        String id = EditorValidation.id(in, "id");
        Quest q = repo.definitions().quests().get(id);
        require(q != null, "unknown", id);
        String mode = EditorValidation.id(in, "mode");
        require(mode.equals("all") || mode.equals("any"), "invalid", mode);
        guardCommands(p, repo, q);
        saveWithDependencies(repo, q,
                new Dependencies(mode.equals("any") ? DependencyMode.ANY : DependencyMode.ALL, q.dependencies().quests()));
    }

    private static List<Reward> rewards(@Nullable RewardTable t) {
        return t == null ? List.of() : t.entries().stream().flatMap(e -> e.rewards().stream()).toList();
    }

    private static void saveTable(ServerPlayer p, JsonObject in, ChronicleRepository repo) {
        RewardTable t = EditorValidation.decode(RewardTable.CODEC, in, "table");
        EditorValidation.texts(t.title(), null);
        require(rewards(t).stream().noneMatch(r -> r.type().equals("reward_table")), "nested_table", t.id());
        ChronicleDefinitions d = repo.definitions();
        EditorValidation.commands(p.hasPermissions(2), d, rewards(d.rewardTables().get(t.id())), rewards(t));
        fits(d, new ChronicleDefinitions(d.groups(), d.chapters(), d.quests(), d.chapterOfQuest(),
                with(d.rewardTables(), t.id(), t)));
        repo.saveRewardTable(t);
    }
}
