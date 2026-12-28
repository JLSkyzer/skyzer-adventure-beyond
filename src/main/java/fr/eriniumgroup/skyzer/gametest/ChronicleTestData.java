package fr.eriniumgroup.skyzer.gametest;

import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import fr.eriniumgroup.skyzer.chronicles.ChronicleRepository;
import fr.eriniumgroup.skyzer.chronicles.model.Chapter;
import fr.eriniumgroup.skyzer.chronicles.model.ChapterGroup;
import fr.eriniumgroup.skyzer.chronicles.model.ChronicleDefinitions;
import fr.eriniumgroup.skyzer.chronicles.model.Quest;
import fr.eriniumgroup.skyzer.chronicles.model.RewardTable;

import java.util.LinkedHashMap;
import java.util.Map;

/** Définitions de Chroniques injectées par les GameTests, sans fichiers. */
public final class ChronicleTestData {

    static final String CHAPTER = "gt_chapitre";

    private ChronicleTestData() {}

    static <T> T decode(Codec<T> codec, String json) {
        return codec.parse(JsonOps.INSTANCE, JsonParser.parseString(json.replace('\'', '"')))
                .getOrThrow(false, e -> { throw new IllegalStateException(e); });
    }

    /** Quête minimale ; {@code extra} = champs en plus (chacun suivi d'une virgule), objectifs et récompenses compris. */
    public static Quest quest(String id, String objectives, String extra) {
        return decode(Quest.CODEC, "{'id':'" + id + "','title':{'fr_fr':'T','en_us':'T'},'description':'d',"
                + "'icon':{'item':'minecraft:book'},'x':0,'y':0," + extra + "'objectives':[" + objectives + "]}");
    }

    static String after(String dependency) {
        return "'dependencies':{'quests':['" + dependency + "']},";
    }

    /** Remplace les définitions par un chapitre fait de ces quêtes. */
    public static void install(Quest... quests) {
        install(Map.of(), quests);
    }

    static RewardTable table(String id, String entries) {
        return decode(RewardTable.CODEC, "{'id':'" + id + "','title':'t','entries':[" + entries + "]}");
    }

    static void install(Map<String, RewardTable> tables, Quest... quests) {
        ChapterGroup group = decode(ChapterGroup.CODEC, "{'id':'gt_groupe','title':'g'}");
        Chapter chapter = decode(Chapter.CODEC, "{'id':'" + CHAPTER + "','title':'c','description':'d',"
                + "'icon':{'item':'minecraft:book'},'group':'gt_groupe','act':1}");
        Map<String, Quest> byId = new LinkedHashMap<>();
        Map<String, String> chapterOf = new LinkedHashMap<>();
        for (Quest q : quests) {
            byId.put(q.id(), q);
            chapterOf.put(q.id(), CHAPTER);
        }
        ChronicleRepository.get().loadForTest(new ChronicleDefinitions(Map.of(group.id(), group),
                Map.of(chapter.id(), chapter), byId, chapterOf, tables));
    }

    /** Revient aux fichiers du serveur. */
    public static void restore() {
        ChronicleRepository.get().reload();
    }
}
