package fr.eriniumgroup.skyzer.gametest;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.chronicles.ChronicleRepository;
import fr.eriniumgroup.skyzer.chronicles.ChroniclesService;
import com.google.gson.JsonObject;
import fr.eriniumgroup.skyzer.chronicles.book.BookActions;
import fr.eriniumgroup.skyzer.chronicles.book.BookJson;
import fr.eriniumgroup.skyzer.chronicles.editor.EditorActions;
import fr.eriniumgroup.skyzer.chronicles.model.Chapter;
import fr.eriniumgroup.skyzer.chronicles.model.ChapterGroup;
import fr.eriniumgroup.skyzer.chronicles.model.ChronicleDefinitions;
import fr.eriniumgroup.skyzer.chronicles.model.Quest;
import fr.eriniumgroup.skyzer.chronicles.tracking.PossessionTicker;
import fr.eriniumgroup.skyzer.chronicles.tracking.VisitTicker;
import fr.eriniumgroup.skyzer.web.WebActionRouter;
import fr.eriniumgroup.skyzer.web.packet.C2SWebAction;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Les Chroniques avec 10 000 quêtes dans 100 chapitres : tout arrive à la page, et le suivi ne charge pas le serveur. */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ChronicleScaleGameTests {

    static final int QUESTS = 10_000, CHAPTERS = 100, PER_CHAPTER = QUESTS / CHAPTERS;
    /** Un objectif de chaque genre suivi, jamais atteint : le pire cas, toutes les quêtes restent à surveiller. */
    private static final String[] GOALS = {
            "{'type':'item','item':'%s','count':9999}", "{'type':'item','tag':'minecraft:logs','count':9999}",
            "{'type':'craft','item':'%s','count':9999}", "{'type':'kill','entity':'minecraft:zombie','count':9999}",
            "{'type':'break','block':'%s','count':9999}", "{'type':'place','block':'%s','count':9999}",
            "{'type':'visit_biome','biome':'minecraft:mushroom_fields'}", "{'type':'visit_structure','structure':'minecraft:stronghold'}",
            "{'type':'zone','dimension':'minecraft:overworld','x':1000000,'y':64,'z':1000000,'radius':8}",
            "{'type':'stat','stat':'minecraft:jump','value':99999}"};
    private static final String[] ITEMS = {"minecraft:stone", "minecraft:dirt", "minecraft:oak_log", "minecraft:sand", "minecraft:gravel",
            "minecraft:cobblestone", "minecraft:glass", "minecraft:bricks", "minecraft:clay", "minecraft:ice"};

    private ChronicleScaleGameTests() {}

    static String id(int i) {
        return "gs_" + i;
    }

    static String chapter(int i) {
        return "gs_c" + i;
    }

    /** Le premier chapitre a les plus longs textes permis : à lui seul il dépasse plusieurs paquets. */
    static String description(int i, String lang) {
        return (lang + " " + i + " ").repeat(700).substring(0, i < PER_CHAPTER ? 3_000 : 250);
    }

    static ChronicleDefinitions definitions(boolean goals) {
        Map<String, ChapterGroup> groups = new LinkedHashMap<>();
        Map<String, Chapter> chapters = new LinkedHashMap<>();
        Map<String, Quest> quests = new LinkedHashMap<>();
        Map<String, String> chapterOf = new LinkedHashMap<>();
        for (int i = 0; i < 10; i++) {
            groups.put("gs_g" + i, ChronicleTestData.decode(ChapterGroup.CODEC, "{'id':'gs_g" + i + "','title':{'fr_fr':'Groupe " + i + "','en_us':'Group " + i + "'},'order':" + i + "}"));
        }
        for (int i = 0; i < CHAPTERS; i++) {
            chapters.put(chapter(i), ChronicleTestData.decode(Chapter.CODEC, "{'id':'" + chapter(i) + "','title':{'fr_fr':'Chapitre " + i + "','en_us':'Chapter " + i
                    + "'},'description':'d','icon':{'item':'minecraft:book'},'group':'gs_g" + i / 10 + "','act':1,'order':" + i + "}"));
        }
        for (int i = 0; i < QUESTS; i++) {
            String goal = goals ? GOALS[i % GOALS.length].formatted(ITEMS[i / GOALS.length % ITEMS.length]) : "{'type':'checkbox'}";
            quests.put(id(i), ChronicleTestData.decode(Quest.CODEC, "{'id':'" + id(i) + "','title':{'fr_fr':'Quête " + i + "','en_us':'Quest " + i
                    + "'},'description':{'fr_fr':'" + description(i, "fr") + "','en_us':'" + description(i, "en") + "'},'icon':{'item':'minecraft:book'},'x':"
                    + i % PER_CHAPTER % 10 + ",'y':" + i % PER_CHAPTER / 10 + ",'objectives':[" + goal + "]}"));
            chapterOf.put(id(i), chapter(i / PER_CHAPTER));
        }
        return new ChronicleDefinitions(groups, chapters, quests, chapterOf, Map.of());
    }

    private static void act(ServerPlayer p, String screen, String action, String json) {
        WebActionRouter.dispatch(p, new C2SWebAction(screen, action, json.replace('\'', '"')));
    }

    private static String french(JsonObject o, String key) {
        return o.getAsJsonObject(key).get("fr_fr").getAsString();
    }

    /** Dix mille quêtes et toutes leurs descriptions arrivent à la page, lues dans les paquets réellement envoyés. */
    @GameTest(template = "empty3x3x3", batch = "chron_scale_book", timeoutTicks = 200_000)
    public static void everyQuestReachesTheBook(GameTestHelper h) {
        ChronicleRepository.get().loadForTest(definitions(false));
        ServerPlayer p = TestPlayers.join(h, "ChBook" + System.nanoTime() % 100_000);
        WebReplay page = new WebReplay(p);
        int[] next = {0};
        long[] last = {0};
        // l'écran d'accueil s'ouvre 40 ticks après la connexion et prendrait la place du livre
        h.runAfterDelay(50, () -> {
            page.read();
            h.assertTrue(BookActions.openBook(p), "livre refusé");
            page.read();
            h.assertTrue(page.state.getAsJsonArray("chapters").size() == CHAPTERS, "chapitres manquants");
        });
        // le sommaire suit en quelques ticks ; ensuite un chapitre toutes les 60 ms, sous la limite de 20 actions par seconde
        h.onEachTick(() -> {
            if (h.getTick() < 70 || next[0] >= CHAPTERS || System.currentTimeMillis() - last[0] < 60) {
                return;
            }
            last[0] = System.currentTimeMillis();
            int c = next[0]++;
            act(p, BookActions.SCREEN, "chapter.open", "{'chapter':'" + chapter(c) + "'}");
            JsonObject shown = page.read().state.getAsJsonObject("chapter");
            h.assertTrue(shown.get("id").getAsString().equals(chapter(c)), "chapitre " + c + " non affiché");
            JsonObject quests = shown.getAsJsonObject("quests");
            h.assertTrue(quests.size() == PER_CHAPTER, "chapitre " + c + " : " + quests.size() + " quêtes");
            for (int i = c * PER_CHAPTER; i < (c + 1) * PER_CHAPTER; i++) {
                JsonObject q = quests.getAsJsonObject(id(i));
                h.assertTrue(french(q, "description").equals(description(i, "fr"))
                        && q.getAsJsonObject("description").get("en_us").getAsString().equals(description(i, "en")), "description abîmée : " + id(i));
            }
        });
        h.succeedWhen(() -> {
            h.assertTrue(next[0] >= CHAPTERS, "chapitres en cours");
            JsonObject index = page.state.getAsJsonObject("index");
            h.assertTrue(index.size() == QUESTS, "sommaire : " + index.size());
            for (int i = 0; i < QUESTS; i++) {
                JsonObject row = index.getAsJsonObject(id(i));
                h.assertTrue(french(row, "title").equals("Quête " + i) && row.get("chapter").getAsString().equals(chapter(i / PER_CHAPTER)),
                        "ligne fausse : " + id(i));
            }
            SkyzerBeyond.LOGGER.info("[mesure] livre : {} paquets, le plus gros {} octets", page.packets, page.biggest);
            TestPlayers.leave(p);
            ChronicleTestData.restore();
        });
    }

    /** L'éditeur aussi : toutes les quêtes dans le sommaire, et une quête modifiée n'en renvoie pas dix mille. */
    @GameTest(template = "empty3x3x3", batch = "chron_scale_editor", timeoutTicks = 400)
    public static void everyQuestReachesTheEditor(GameTestHelper h) {
        ChronicleRepository.get().loadForTest(definitions(false));
        ServerPlayer p = TestPlayers.join(h, "ChEdit" + System.nanoTime() % 100_000);
        TestPlayers.op(p);
        WebReplay page = new WebReplay(p);
        int[] sent = {0};
        h.startSequence().thenIdle(50).thenExecute(() -> {
            page.read();
            h.assertTrue(EditorActions.open(p), "éditeur refusé");
        }).thenIdle(20).thenExecute(() -> {
            JsonObject all = page.read().state.getAsJsonObject("all");
            h.assertTrue(all.size() == QUESTS && page.state.get("total").getAsInt() == QUESTS, "sommaire : " + all.size());
            h.assertTrue(page.state.getAsJsonObject("quests").size() == PER_CHAPTER, "chapitre incomplet");
            sent[0] = page.packets;
            act(p, EditorActions.SCREEN, "chapter.open", "{'id':'" + chapter(50) + "'}");
            page.read();
            h.assertTrue(page.state.get("chapter").getAsString().equals(chapter(50)), "chapitre non affiché");
            h.assertTrue(page.state.getAsJsonObject("all").size() == QUESTS, "sommaire perdu");
            h.assertTrue(page.packets - sent[0] <= 2, "tout est reparti : " + (page.packets - sent[0]));
        }).thenExecute(() -> {
            TestPlayers.leave(p);
            ChronicleTestData.restore();
        }).thenSucceed();
    }

    /** Médiane de {@code n} passages, en millisecondes. */
    private static double measure(String what, int n, Runnable r) {
        // un serveur tourne depuis longtemps : le premier passage, à froid, ne dit rien de sa charge
        for (int i = 0; i < 5 * n; i++) {
            r.run();
        }
        long[] t = new long[n];
        for (int i = 0; i < n; i++) {
            long from = System.nanoTime();
            r.run();
            t[i] = System.nanoTime() - from;
        }
        Arrays.sort(t);
        double ms = t[n / 2] / 1e6;
        SkyzerBeyond.LOGGER.info("[mesure] {} : {} ms (pire {} ms)", what, String.format("%.3f", ms), String.format("%.3f", t[n - 1] / 1e6));
        return ms;
    }

    @GameTest(template = "empty3x3x3", batch = "chron_scale_cost", timeoutTicks = 2000)
    public static void trackingStaysCheap(GameTestHelper h) {
        ChronicleRepository.get().loadForTest(definitions(true));
        ServerPlayer p = TestPlayers.join(h, "ChCost" + System.nanoTime() % 100_000);
        ChroniclesService service = ChroniclesService.get(p.server);
        try {
            List<Item> items = ForgeRegistries.ITEMS.getValues().stream().limit(37).toList();
            for (int i = 1; i < 37; i++) {
                p.getInventory().setItem(i - 1, new ItemStack(items.get(i)));
            }
            List<ServerPlayer> team = List.of(p);
            BlockPos at = h.absolutePos(new BlockPos(1, 1, 1));
            Runnable dig = () -> MinecraftForge.EVENT_BUS.post(new BlockEvent.BreakEvent(h.getLevel(), at, Blocks.STONE.defaultBlockState(), p));
            double possession = measure("inventaire et statistiques, une équipe", 60, () -> PossessionTicker.evaluate(p.server, p.getUUID(), team));
            double visit = measure("lieux, un joueur", 60, () -> VisitTicker.check(p));
            double broken = measure("un bloc cassé", 60, dig);
            double tick = measure("quêtes à refaire", 60, service::tick);
            double act = measure("acte courant", 60, () -> service.currentAct(p.getUUID()));
            double unclaimed = measure("récompenses en attente", 60, () -> service.unclaimedCount(p.getUUID()));
            measure("livre complet", 10, () -> BookJson.forPlayer(p, chapter(1)));
            // tout fini et réclamé : le joueur de fin de partie
            for (int i = 0; i < QUESTS; i++) {
                var progress = new fr.eriniumgroup.skyzer.chronicles.progress.QuestProgress();
                progress.complete = true;
                progress.completions = 1;
                service.data().teams.computeIfAbsent(p.getUUID(), k -> new LinkedHashMap<>()).put(id(i), progress);
                service.data().claimed.computeIfAbsent(p.getUUID(), k -> new LinkedHashMap<>()).put(id(i) + "@" + p.getUUID(), 1);
            }
            ChronicleRepository.get().loadForTest(definitions(true));
            double done = measure("récompenses en attente, tout fini", 25, () -> service.unclaimedCount(p.getUUID()));
            h.assertTrue(possession < 5 && visit < 5 && broken < 1 && tick < 2 && act < 2 && unclaimed < 5 && done < 10,
                    "suivi trop lourd : voir les lignes [mesure] du journal");
        } finally {
            service.data().teams.remove(p.getUUID());
            service.data().claimed.remove(p.getUUID());
            TestPlayers.leave(p);
            ChronicleTestData.restore();
        }
        h.succeed();
    }
}
