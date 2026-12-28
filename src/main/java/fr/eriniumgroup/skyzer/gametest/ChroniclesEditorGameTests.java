package fr.eriniumgroup.skyzer.gametest;

import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.chronicles.ChronicleRepository;
import fr.eriniumgroup.skyzer.chronicles.ChroniclesService;
import fr.eriniumgroup.skyzer.chronicles.editor.EditorActions;
import fr.eriniumgroup.skyzer.chronicles.editor.ItemSearch;
import fr.eriniumgroup.skyzer.chronicles.model.LocalizedText;
import fr.eriniumgroup.skyzer.chronicles.model.Quest;
import fr.eriniumgroup.skyzer.chronicles.progress.QuestStatus;
import fr.eriniumgroup.skyzer.web.WebActionRouter;
import fr.eriniumgroup.skyzer.web.packet.C2SWebAction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/** Éditeur des Chroniques (M7), par les actions de la page. Écrit de vrais fichiers {@code gt_*}, retirés à la fin. */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ChroniclesEditorGameTests {

    private ChroniclesEditorGameTests() {}

    private static void act(ServerPlayer p, String action, String json) {
        WebActionRouter.dispatch(p, new C2SWebAction(EditorActions.SCREEN, action, json.replace('\'', '"')));
    }

    private static ServerPlayer staff(GameTestHelper h, String name) {
        ServerPlayer p = TestPlayers.join(h, name);
        TestPlayers.op(p);
        h.assertTrue(EditorActions.open(p), "éditeur refusé au staff");
        return p;
    }

    private static ChronicleRepository repo() {
        return ChronicleRepository.get();
    }

    private static void delete(Path path) {
        if (!Files.exists(path)) {
            return;
        }
        try (Stream<Path> s = Files.walk(path)) {
            s.sorted(Comparator.reverseOrder()).forEach(f -> f.toFile().delete());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Crée le chapitre {@code id} (et son groupe) avec deux quêtes ; rend leurs identifiants. */
    private static List<String> twoQuests(ServerPlayer p, String id) {
        act(p, "group.save", "{'group':{'id':'" + id + "_g','title':'g'}}");
        act(p, "chapter.create", "{'id':'" + id + "','group':'" + id + "_g'}");
        act(p, "quest.create", "{'chapter':'" + id + "','x':0,'y':0}");
        act(p, "quest.create", "{'chapter':'" + id + "','x':2,'y':0}");
        return repo().definitions().questsOfChapter(id).stream().map(Quest::id).toList();
    }

    private static void cleanup(ServerPlayer p, String id) {
        act(p, "chapter.delete", "{'id':'" + id + "'}");
        act(p, "group.delete", "{'id':'" + id + "_g'}");
        TestPlayers.leave(p);
        delete(repo().root().resolve("chapters").resolve(id));
        repo().reload();
    }

    /** Une quête créée est un brouillon : la rend visible, comme le bouton « Publier ». */
    private static void publish(ServerPlayer p, String chapter, String id) {
        act(p, "quest.save", save(chapter, repo().definitions().quests().get(id).withDraft(false), "t"));
    }

    private static String save(String chapter, Quest q, String title) {
        JsonObject json = Quest.CODEC.encodeStart(JsonOps.INSTANCE, q).result().orElseThrow().getAsJsonObject();
        json.add("title", LocalizedText.literal(title, title).toJson());
        JsonObject out = new JsonObject();
        out.addProperty("chapter", chapter);
        out.add("quest", json);
        return out.toString();
    }

    @GameTest(template = "empty3x3x3", batch = "chron_editor_create")
    public static void editorCreatesChapterAndLinkedQuestsThenReload(GameTestHelper h) {
        ServerPlayer p = staff(h, "EdCreate");
        try {
            List<String> ids = twoQuests(p, "gt_editor");
            h.assertTrue(ids.size() == 2, "quêtes créées : " + ids);
            act(p, "link.add", "{'from':'" + ids.get(0) + "','to':'" + ids.get(1) + "'}");
            ChronicleRepository fresh = new ChronicleRepository(repo().root());
            fresh.reload();
            h.assertTrue(fresh.definitions().chapters().containsKey("gt_editor"), "chapitre absent après relecture");
            h.assertTrue(fresh.definitions().quests().get(ids.get(0)).dependencies().quests().equals(List.of(ids.get(1))),
                    "dépendance absente après relecture");
            h.assertTrue(Files.isRegularFile(repo().root().resolve("chapters/gt_editor/chapter.json")), "fichier absent");
        } finally {
            cleanup(p, "gt_editor");
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "chron_editor_denied")
    public static void nonStaffCannotEdit(GameTestHelper h) {
        ServerPlayer p = TestPlayers.join(h, "EdDenied");
        try {
            h.assertFalse(EditorActions.open(p), "éditeur ouvert sans droit");
            fr.eriniumgroup.skyzer.web.WebSessions.open(p, EditorActions.SCREEN, null);
            act(p, "group.save", "{'group':{'id':'gt_intrus','title':'g'}}");
            h.assertFalse(repo().definitions().groups().containsKey("gt_intrus"), "groupe écrit sans droit");
        } finally {
            TestPlayers.leave(p);
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "chron_editor_stale")
    public static void staleRevisionIsRejected(GameTestHelper h) {
        ServerPlayer p = staff(h, "EdStale");
        try {
            String id = twoQuests(p, "gt_stale").get(0);
            Quest base = repo().definitions().quests().get(id);
            act(p, "quest.save", save("gt_stale", base, "premier"));
            act(p, "quest.save", save("gt_stale", base, "second"));
            Quest stored = repo().definitions().quests().get(id);
            h.assertTrue(stored.title().resolve("fr_fr").equals("premier"), "sauvegarde périmée acceptée");
            h.assertTrue(stored.revision() == base.revision() + 1, "révision non incrémentée");
        } finally {
            cleanup(p, "gt_stale");
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "chron_editor_cycle")
    public static void linkCreatingCycleIsRefused(GameTestHelper h) {
        ServerPlayer p = staff(h, "EdCycle");
        try {
            List<String> ids = twoQuests(p, "gt_cycle");
            act(p, "link.add", "{'from':'" + ids.get(0) + "','to':'" + ids.get(1) + "'}");
            act(p, "link.add", "{'from':'" + ids.get(1) + "','to':'" + ids.get(0) + "'}");
            h.assertTrue(repo().definitions().quests().get(ids.get(1)).dependencies().quests().isEmpty(), "cycle écrit");
        } finally {
            cleanup(p, "gt_cycle");
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "chron_editor_ids")
    public static void deletedQuestIdIsNeverReused(GameTestHelper h) {
        ServerPlayer p = staff(h, "EdIds");
        try {
            List<String> ids = twoQuests(p, "gt_ids");
            publish(p, "gt_ids", ids.get(1));
            ChroniclesService.get(p.server).forceComplete(p.getUUID(), ids.get(1));
            act(p, "quest.delete", "{'id':'" + ids.get(1) + "'}");
            act(p, "quest.create", "{'chapter':'gt_ids','x':4,'y':0}");
            String created = repo().definitions().questsOfChapter("gt_ids").get(1).id();
            h.assertTrue(!created.equals(ids.get(1)), "identifiant repris : " + created);
            h.assertTrue(ChroniclesService.get(p.server).progress(p.getUUID(), created) == null, "progression héritée");
        } finally {
            cleanup(p, "gt_ids");
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "chron_editor_table")
    public static void usedRewardTableCannotBeDeleted(GameTestHelper h) {
        ServerPlayer p = staff(h, "EdTable");
        try {
            String id = twoQuests(p, "gt_used").get(0);
            act(p, "table.save", "{'table':{'id':'gt_used_t','title':'t','entries':[{'weight':1,"
                    + "'rewards':[{'type':'xp','points':1}]}]}}");
            Quest q = repo().definitions().quests().get(id);
            JsonObject saved = com.google.gson.JsonParser.parseString(save("gt_used", q, "t")).getAsJsonObject();
            saved.getAsJsonObject("quest").add("rewards",
                    com.google.gson.JsonParser.parseString("[{\"type\":\"reward_table\",\"table\":\"gt_used_t\"}]"));
            act(p, "quest.save", saved.toString());
            h.assertTrue(repo().definitions().quests().get(id).rewards().size() == 1, "récompense non enregistrée");
            act(p, "table.delete", "{'id':'gt_used_t'}");
            h.assertTrue(repo().definitions().rewardTables().containsKey("gt_used_t"), "table utilisée supprimée");
            act(p, "quest.delete", "{'id':'" + id + "'}");
            act(p, "table.delete", "{'id':'gt_used_t'}");
            h.assertFalse(repo().definitions().rewardTables().containsKey("gt_used_t"), "table libre non supprimée");
        } finally {
            cleanup(p, "gt_used");
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "chron_editor_repeat")
    public static void repeatableWithoutDelayIsRefused(GameTestHelper h) {
        ServerPlayer p = staff(h, "EdRepeat");
        try {
            String id = twoQuests(p, "gt_delay").get(0);
            Quest q = repo().definitions().quests().get(id);
            act(p, "quest.save", save("gt_delay", q, "t").replace("\"repeatable\":false", "\"repeatable\":true"));
            h.assertFalse(repo().definitions().quests().get(id).repeatable(), "répétable sans délai acceptée");
        } finally {
            cleanup(p, "gt_delay");
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "chron_editor_search")
    public static void searchPagesBy48(GameTestHelper h) {
        ItemSearch.Page first = ItemSearch.search("@minecraft", 0);
        h.assertTrue(first.ids().size() == 48 && first.pages() > 1, "page de 48 attendue");
        h.assertTrue(first.ids().stream().allMatch(i -> i.getNamespace().equals("minecraft")), "filtre de mod");
        h.assertTrue(ItemSearch.search("iron_ingot", 0).ids().stream().anyMatch(i -> i.getPath().equals("iron_ingot")),
                "recherche par identifiant");
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "chron_editor_draft")
    public static void createdQuestStaysADraftUntilPublished(GameTestHelper h) {
        ServerPlayer p = staff(h, "EdDraft");
        try {
            String id = twoQuests(p, "gt_draft").get(0);
            ChroniclesService service = ChroniclesService.get(p.server);
            h.assertTrue(service.status(p.getUUID(), id) == QuestStatus.HIDDEN, "nouvelle quête déjà visible");
            publish(p, "gt_draft", id);
            h.assertTrue(service.status(p.getUUID(), id) == QuestStatus.AVAILABLE, "quête publiée invisible");
        } finally {
            cleanup(p, "gt_draft");
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "chron_editor_move")
    public static void questIsCopiedMovedDeletedRestoredAndUndone(GameTestHelper h) {
        ServerPlayer p = staff(h, "EdMove");
        try {
            List<String> ids = twoQuests(p, "gt_from");
            act(p, "chapter.create", "{'id':'gt_dest','group':'gt_from_g'}");
            act(p, "quest.copy", "{'id':'" + ids.get(0) + "'}");
            h.assertTrue(repo().definitions().questsOfChapter("gt_from").size() == 3, "copie absente");
            act(p, "undo", "{}");
            h.assertTrue(repo().definitions().questsOfChapter("gt_from").size() == 2, "copie non défaite");
            act(p, "quest.chapter", "{'id':'" + ids.get(0) + "','chapter':'gt_dest'}");
            h.assertTrue("gt_dest".equals(repo().definitions().chapterOfQuest().get(ids.get(0))), "quête non déplacée");
            ChronicleRepository fresh = new ChronicleRepository(repo().root());
            fresh.reload();
            h.assertTrue(fresh.definitions().questsOfChapter("gt_from").size() == 1
                    && fresh.definitions().questsOfChapter("gt_dest").size() == 1, "fichier resté dans l'ancien chapitre");
            act(p, "quest.delete", "{'id':'" + ids.get(0) + "'}");
            h.assertFalse(repo().definitions().quests().containsKey(ids.get(0)), "quête non supprimée");
            String file = repo().trashed(50).stream().filter(t -> t.id().equals(ids.get(0))).findFirst().orElseThrow().file();
            act(p, "chapter.open", "{'id':'gt_from','chapter':'gt_from'}");
            act(p, "trash.restore", "{'file':'" + file + "'}");
            h.assertTrue(repo().definitions().quests().containsKey(ids.get(0)), "quête non restaurée");
        } finally {
            act(p, "chapter.delete", "{'id':'gt_dest'}");
            delete(repo().root().resolve("chapters/gt_dest"));
            cleanup(p, "gt_from");
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "chron_editor_target")
    public static void unknownTargetIsRefusedWithCloseNames(GameTestHelper h) {
        ServerPlayer p = staff(h, "EdTarget");
        try {
            String id = twoQuests(p, "gt_target").get(0);
            JsonObject in = com.google.gson.JsonParser.parseString(save("gt_target", repo().definitions().quests().get(id), "t")).getAsJsonObject();
            in.getAsJsonObject("quest").add("objectives", com.google.gson.JsonParser.parseString("[{\"type\":\"item\",\"item\":\"minecraft:iron_ingott\"}]"));
            act(p, "quest.save", in.toString());
            h.assertFalse(repo().definitions().quests().get(id).objectives().toString().contains("iron_ingott"), "cible inconnue enregistrée");
        } finally {
            cleanup(p, "gt_target");
        }
        h.succeed();
    }
}
