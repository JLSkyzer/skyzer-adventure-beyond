package fr.eriniumgroup.skyzer.contracts;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import fr.eriniumgroup.skyzer.chronicles.model.Chapter;
import fr.eriniumgroup.skyzer.chronicles.model.ChapterGroup;
import fr.eriniumgroup.skyzer.chronicles.model.Quest;
import fr.eriniumgroup.skyzer.chronicles.model.RewardTable;
import fr.eriniumgroup.skyzer.chronicles.objective.Objective;
import fr.eriniumgroup.skyzer.chronicles.objective.ObjectiveCodecs;
import fr.eriniumgroup.skyzer.chronicles.objective.ObjectiveType;
import fr.eriniumgroup.skyzer.chronicles.reward.ChoiceReward;
import fr.eriniumgroup.skyzer.chronicles.reward.RewardTableReward;
import fr.eriniumgroup.skyzer.codex.CodexCollection;
import fr.eriniumgroup.skyzer.codex.daily.DailyRewards;
import fr.eriniumgroup.skyzer.codex.loot.CodexLootConfig;
import fr.eriniumgroup.skyzer.codex.reward.CodexFragmentReward;
import fr.eriniumgroup.skyzer.contracts.draw.RewardPools;
import fr.eriniumgroup.skyzer.contracts.draw.RewardScale;
import fr.eriniumgroup.skyzer.contracts.gen.DifficultyConfig;
import fr.eriniumgroup.skyzer.contracts.gen.FilterConfig;
import fr.eriniumgroup.skyzer.contracts.reward.CosmeticReward;
import fr.eriniumgroup.skyzer.contracts.reward.ReputationReward;
import fr.eriniumgroup.skyzer.contracts.reward.TitleReward;
import fr.eriniumgroup.skyzer.earlywindow.scene.SceneManifest;
import fr.eriniumgroup.skyzer.economy.reward.Reward;
import fr.eriniumgroup.skyzer.economy.reward.RewardTypes;
import fr.eriniumgroup.skyzer.essentials.kit.Kit;
import fr.eriniumgroup.skyzer.essentials.warp.Warp;
import fr.eriniumgroup.skyzer.shop.catalog.Article;
import fr.eriniumgroup.skyzer.shop.catalog.Category;
import fr.eriniumgroup.skyzer.spawn.tavern.TavernEntry;
import fr.eriniumgroup.skyzer.spawn.welcome.WelcomePage;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Les notices {@code LISEZMOI} : chaque exemple JSON se lit avec le vrai lecteur, chaque dossier a la sienne. */
class LisezMoiTest {

    private static final String BASE = "/defaults/skyzer_beyond/";
    private static final Pattern BLOCK = Pattern.compile("```json\\n(.*?)\\n```", Pattern.DOTALL);
    private static final Pattern TAGGED = Pattern.compile("<!-- test: (\\w+) -->\\n```json\\n(.*?)\\n```", Pattern.DOTALL);
    private static final Set<String> rewardTypes = new HashSet<>();

    @BeforeAll
    static void boot() {
        SharedConstants.tryDetectVersion();
        try {
            Bootstrap.bootStrap(); // piles d'objets et clés de dimension (kits, warps)
        } catch (ExceptionInInitializerError e) {
            // sans FML, seule l'ultime étape (réseau de Forge) échoue : les registres sont déjà remplis
        }
        RewardTypes.registerBuiltins();
        // mêmes noms que les *Setup du mod
        register(RewardTableReward.TYPE, RewardTableReward.CODEC);
        register(ChoiceReward.TYPE, ChoiceReward.CODEC);
        register("codex_fragment", CodexFragmentReward.CODEC);
        register("reputation", ReputationReward.CODEC);
        register("title", TitleReward.CODEC);
        register("cosmetic", CosmeticReward.CODEC);
    }

    /** Les tests partagent la JVM : un autre a pu enregistrer le type avant. */
    private static void register(String type, Codec<? extends Reward> codec) {
        if (!RewardTypes.ids().contains(type)) {
            RewardTypes.register(type, codec);
        }
    }

    private static String resource(String name) throws IOException {
        try (InputStream in = LisezMoiTest.class.getResourceAsStream(BASE + name)) {
            assertNotNull(in, name + " absent");
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).replace("\r\n", "\n");
        }
    }

    private static List<String> index() throws IOException {
        return resource("index.txt").lines().map(String::strip).filter(l -> !l.isEmpty() && !l.startsWith("#")).toList();
    }

    private static <T> T decode(Codec<T> codec, JsonElement json) {
        DataResult<T> r = codec.parse(JsonOps.INSTANCE, json);
        assertFalse(r.error().isPresent(), () -> r.error().get().message() + " : " + json);
        return r.result().orElseThrow();
    }

    @Test
    void chaqueDossierASaNoticeListee() throws IOException {
        List<String> index = index();
        Set<String> folders = new LinkedHashSet<>();
        index.stream().filter(e -> e.contains("/")).forEach(e -> folders.add(e.substring(0, e.indexOf('/'))));
        // dossiers créés par le code, avec ou sans exemple
        Pattern of = Pattern.compile("DataDir\\.of\\(\"([a-z0-9_]+)\"\\)");
        try (Stream<Path> files = Files.walk(Path.of("src/main/java"))) {
            for (Path f : files.filter(p -> p.toString().endsWith(".java")).toList()) {
                Matcher m = of.matcher(Files.readString(f));
                while (m.find()) {
                    folders.add(m.group(1));
                }
            }
        }
        folders.add("loading"); // lu par le jar de l'écran de chargement
        for (String folder : folders) {
            assertTrue(index.contains(folder + "/LISEZMOI.md"), folder + "/LISEZMOI.md absent de index.txt");
            assertFalse(resource(folder + "/LISEZMOI.md").isBlank());
        }
    }

    @Test
    void chaqueExempleDesNoticesSeLit() throws IOException {
        Set<String> kinds = new HashSet<>();
        Set<ObjectiveType> objectives = new HashSet<>();
        for (String name : index().stream().filter(e -> e.substring(e.lastIndexOf('/') + 1).startsWith("LISEZMOI.")).toList()) {
            String text = resource(name);
            int blocks = (int) BLOCK.matcher(text).results().count();
            Matcher m = TAGGED.matcher(text);
            int tagged = 0;
            while (m.find()) {
                tagged++;
                kinds.add(m.group(1));
                check(m.group(1), m.group(2), objectives);
            }
            assertEquals(blocks, tagged, name + " : un bloc json sans <!-- test: … -->");
        }
        assertTrue(kinds.containsAll(List.of("quest", "chapter", "groups", "codex_loot", "daily", "taverne")), kinds.toString());
        assertEquals(Set.of(ObjectiveType.values()), objectives, "un type d'objectif n'est pas documenté");
        assertEquals(RewardTypes.ids(), rewardTypes, "un type de récompense n'est pas documenté");
    }

    private static void check(String kind, String text, Set<ObjectiveType> objectives) {
        JsonElement json = JsonParser.parseString(text);
        switch (kind) {
            case "groups" -> decode(ChapterGroup.LIST, json);
            case "chapter" -> decode(Chapter.CODEC, json);
            case "quest" -> decode(Quest.CODEC, json);
            case "reward_table" -> decode(RewardTable.CODEC, json);
            case "objectives" -> json.getAsJsonArray().forEach(e -> {
                Objective o = decode(ObjectiveCodecs.CODEC, e);
                objectives.add(o.type());
            });
            case "rewards" -> json.getAsJsonArray().forEach(e -> rewardTypes.add(decode(Reward.CODEC, e).type()));
            case "kit" -> decode(Kit.CODEC, json);
            case "warp" -> decode(Warp.CODEC, json);
            case "categories" -> decode(Category.CODEC.listOf(), json);
            case "articles" -> decode(Article.CODEC.listOf(), json);
            case "taverne" -> decode(TavernEntry.LIST_CODEC, json);
            case "welcome" -> assertTrue(WelcomePage.parse(text).isPresent(), text);
            case "rumors" -> json.getAsJsonArray().forEach(e -> assertTrue(e.getAsJsonObject().has("fr_fr")
                    && e.getAsJsonObject().has("en_us"), text));
            case "codex" -> CodexCollection.parse(json, "exemple");
            case "codex_loot" -> CodexLootConfig.parse(text);
            case "daily" -> DailyRewards.parse(text);
            case "filters" -> FilterConfig.parse(json);
            case "difficulty" -> DifficultyConfig.parse(json);
            case "rewards_scale" -> RewardScale.parse(json);
            case "pool" -> RewardPools.parse(json);
            case "reputation" -> ContractsFiles.parseReputation(json);
            case "titles" -> ContractsFiles.parseTitles(json);
            case "cosmetics" -> assertEquals(json.getAsJsonObject().getAsJsonArray("cosmetics").size(),
                    ContractsFiles.parseCosmetics(json).size());
            case "manifest" -> SceneManifest.parse(new StringReader(text));
            default -> throw new AssertionError("exemple non vérifié : " + kind);
        }
    }
}
