package fr.eriniumgroup.skyzer.shop.catalog;

import fr.eriniumgroup.skyzer.core.progress.SkyzerOrder;
import fr.eriniumgroup.skyzer.shop.Trend;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CatalogTest {

    @TempDir Path dir;

    private static final String ARTICLE_COMPLET = """
            [{
              "id": "fer", "item": "minecraft:iron_ingot", "nbt": "{CustomModelData:3}", "match": "id",
              "buyPrice": 250, "sellPrice": 120, "stock": 340, "dailyLimit": 64,
              "reputation": { "order": "engrenage", "tier": 2 },
              "category": "materiaux", "order": 4,
              "name": { "fr_fr": "Lingot de fer", "en_us": "Iron ingot" },
              "description": { "fr_fr": "Du fer.", "en_us": "Iron." },
              "acceptDamaged": false, "acceptEnchanted": false
            }]
            """;

    private ShopCatalog load(String articlesJson) {
        write("articles/materiaux.json", articlesJson);
        return CatalogLoader.load(dir).catalog();
    }

    private void write(String rel, String content) {
        try {
            Path f = dir.resolve(rel);
            Files.createDirectories(f.getParent());
            Files.writeString(f, content, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Article article(String id, String nameFr, long buy, int order) {
        return new Article(id, new ResourceLocation("minecraft", id), Optional.empty(), ItemMatch.ID,
                OptionalLong.of(buy), OptionalLong.of(buy / 2), OptionalLong.empty(), OptionalInt.empty(), Optional.empty(),
                "materiaux", order, CatalogText.of(nameFr, nameFr), CatalogText.EMPTY, false, false);
    }

    private static CatalogPage page(ShopCatalog c, ShopQuery q, Predicate<Article> visible) {
        return c.query(q, visible, a -> q.sellTab() ? a.sellPrice().orElse(0) : a.buyPrice().orElse(0), a -> Trend.FLAT, "fr_fr");
    }

    @Test void lArticleCompletSeLitAvecTousSesChamps() {
        Article a = load(ARTICLE_COMPLET).article("fer").orElseThrow();
        assertEquals(new ResourceLocation("minecraft", "iron_ingot"), a.item());
        assertEquals(3, a.nbt().orElseThrow().getInt("CustomModelData"));
        assertEquals(ItemMatch.ID, a.match());
        assertEquals(OptionalLong.of(250), a.buyPrice());
        assertEquals(OptionalLong.of(120), a.sellPrice());
        assertEquals(OptionalLong.of(340), a.stock());
        assertEquals(OptionalInt.of(64), a.dailyLimit());
        assertEquals(Optional.of(new RepRequirement(SkyzerOrder.ENGRENAGE, 2)), a.reputation());
        assertEquals("materiaux", a.category());
        assertEquals(4, a.order());
        assertEquals("Lingot de fer", a.name().resolve("fr_fr"));
        assertEquals("Iron ingot", a.name().resolve("en_us"));
        assertEquals("Iron ingot", a.name().resolve("de_de"));
        assertEquals("Iron.", a.description().resolve("en_us"));
        assertFalse(a.acceptDamaged());
        assertFalse(a.acceptEnchanted());
    }

    @Test void unPrixAbsentDesactiveLAchatOuLeRachat() {
        ShopCatalog c = load("""
                [{ "id": "a", "item": "minecraft:stone", "category": "x", "sellPrice": 10 },
                 { "id": "b", "item": "minecraft:dirt", "category": "x", "buyPrice": 5, "sellPrice": null }]
                """);
        Article a = c.article("a").orElseThrow();
        Article b = c.article("b").orElseThrow();
        assertFalse(a.buyable());
        assertTrue(a.sellable());
        assertTrue(b.buyable());
        assertFalse(b.sellable());
        assertEquals(ItemMatch.STRICT, a.match());
    }

    @Test void unFichierInvalideEstSignaleIgnoreEtNonReecrit() throws IOException {
        write("articles/materiaux.json", ARTICLE_COMPLET);
        write("articles/tech.json", "{ pas du json");
        Path bad = dir.resolve("articles/tech.json");
        byte[] before = Files.readAllBytes(bad);
        long modified = Files.getLastModifiedTime(bad).toMillis();
        LoadReport r = CatalogLoader.load(dir);
        assertEquals(1, r.warnings().size());
        assertTrue(r.catalog().article("fer").isPresent());
        assertEquals(1, r.catalog().articles().size());
        assertTrue(java.util.Arrays.equals(before, Files.readAllBytes(bad)));
        assertEquals(modified, Files.getLastModifiedTime(bad).toMillis());
    }

    @Test void unIdEnDoubleGardeLePremierEtAvertit() {
        write("articles/a.json", "[{ \"id\": \"x\", \"item\": \"minecraft:stone\", \"category\": \"a\", \"buyPrice\": 1 }]");
        write("articles/b.json", "[{ \"id\": \"x\", \"item\": \"minecraft:dirt\", \"category\": \"b\", \"buyPrice\": 2 }]");
        LoadReport r = CatalogLoader.load(dir);
        assertEquals(1, r.warnings().size());
        assertEquals(1, r.catalog().articles().size());
        assertEquals(new ResourceLocation("minecraft", "stone"), r.catalog().article("x").orElseThrow().item());
    }

    @Test void unRachatPlusCherQueLAchatEstSignale() {
        write("articles/a.json", "[{ \"id\": \"x\", \"item\": \"minecraft:stone\", \"category\": \"a\", \"buyPrice\": 300, \"sellPrice\": 600 },"
                + "{ \"id\": \"egal\", \"item\": \"minecraft:dirt\", \"category\": \"a\", \"buyPrice\": 5, \"sellPrice\": 5 }]");
        LoadReport r = CatalogLoader.load(dir);
        assertEquals(1, r.warnings().size());
        assertTrue(r.warnings().get(0).contains("'x'"));
        assertEquals(2, r.catalog().articles().size());
    }

    @Test void laRechercheIgnoreCasseEtAccents() {
        ShopCatalog c = new ShopCatalog(List.of(), List.of(article("iron_ingot", "Lingot de fer", 250, 1), article("dirt", "Terre", 10, 2)));
        for (String t : new String[]{"LINGOT", "lingot", "lingôt", "iron_ingot"}) {
            CatalogPage p = page(c, new ShopQuery(t, "", ShopSort.NAME, 0, false), a -> true);
            assertEquals(1, p.total(), t);
            assertEquals("iron_ingot", p.items().get(0).id(), t);
        }
    }

    @Test void laPaginationDonneDouzeParPage() {
        List<Article> all = new ArrayList<>();
        for (int i = 0; i < 30; i++) {
            all.add(article("a" + i, "Article " + String.format("%02d", i), 100 + i, i));
        }
        ShopCatalog c = new ShopCatalog(List.of(), all);
        CatalogPage p0 = page(c, new ShopQuery("", "", ShopSort.NAME, 0, false), a -> true);
        CatalogPage p2 = page(c, new ShopQuery("", "", ShopSort.NAME, 2, false), a -> true);
        assertEquals(3, p0.pages());
        assertEquals(30, p0.total());
        assertEquals(12, p0.items().size());
        assertEquals(6, p2.items().size());
        assertEquals(2, page(c, new ShopQuery("", "", ShopSort.NAME, 99, false), a -> true).page());
    }

    @Test void leTriParPrixEtParNom() {
        ShopCatalog c = new ShopCatalog(List.of(), List.of(
                article("c", "Épée", 300, 3), article("a", "Zinc", 100, 2), article("b", "Arc", 100, 1), article("d", "Eau", 200, 4)));
        List<String> asc = page(c, new ShopQuery("", "", ShopSort.PRICE_ASC, 0, false), x -> true).items().stream().map(Article::id).toList();
        assertEquals(List.of("b", "a", "d", "c"), asc); // ex-aequo b/a : order 1 puis 2
        List<String> desc = page(c, new ShopQuery("", "", ShopSort.PRICE_DESC, 0, false), x -> true).items().stream().map(Article::id).toList();
        assertEquals(List.of("c", "d", "b", "a"), desc);
        List<String> name = page(c, new ShopQuery("", "", ShopSort.NAME, 0, false), x -> true).items().stream().map(Article::id).toList();
        assertEquals(List.of("b", "d", "c", "a"), name); // Arc, Eau, Épée (é après e, avant z), Zinc
    }

    @Test void unArticleInvisibleNeSortNiEnListeNiEnRecherche() {
        ShopCatalog c = new ShopCatalog(List.of(), List.of(article("reserve", "Réservé", 100, 1), article("libre", "Libre", 100, 2)));
        Predicate<Article> visible = a -> !a.id().equals("reserve");
        assertEquals(1, page(c, new ShopQuery("", "", ShopSort.NAME, 0, false), visible).total());
        assertEquals(0, page(c, new ShopQuery("reserve", "", ShopSort.NAME, 0, false), visible).total());
        assertEquals(0, page(c, new ShopQuery("Réservé", "", ShopSort.NAME, 0, false), visible).total());
    }

    @Test void lesFichiersDExempleSeLisentEtSontListes() throws IOException {
        Path examples = Path.of("src/main/resources/defaults/skyzer_beyond/shop");
        LoadReport r = CatalogLoader.load(examples);
        assertTrue(r.warnings().isEmpty(), r.warnings().toString());
        assertEquals(List.of("materiaux", "magie", "tech", "espace"), r.catalog().categories().stream().map(Category::id).toList());
        assertEquals(4, r.catalog().categories().size());
        assertTrue(r.catalog().articles().size() >= 3);
        List<String> index = Files.readAllLines(Path.of("src/main/resources/defaults/skyzer_beyond/index.txt"));
        try (var files = Files.walk(examples)) {
            for (Path f : files.filter(Files::isRegularFile).toList()) {
                String rel = "shop/" + examples.relativize(f).toString().replace(java.io.File.separatorChar, '/');
                assertTrue(index.contains(rel), rel + " absent de index.txt");
            }
        }
    }

    @Test void lEditeurReecritLeFichierDeLaCategorieEtLeRelit() throws IOException {
        Article a = article("fer", "Lingot de fer", 250, 1);
        CatalogWriter.saveArticle(dir, a);
        assertEquals(a, CatalogLoader.load(dir).catalog().article("fer").orElseThrow());
        Article modified = new Article("fer", a.item(), Optional.empty(), ItemMatch.STRICT, OptionalLong.of(300), OptionalLong.empty(),
                OptionalLong.of(5), OptionalInt.of(8), Optional.of(new RepRequirement(SkyzerOrder.SEVE, 1)), "magie", 2,
                a.name(), a.description(), true, true);
        CatalogWriter.saveArticle(dir, modified);
        ShopCatalog c = CatalogLoader.load(dir).catalog();
        assertEquals(1, c.articles().size());
        assertEquals(modified, c.article("fer").orElseThrow());
        CatalogWriter.deleteArticle(dir, "fer");
        assertEquals(0, CatalogLoader.load(dir).catalog().articles().size());
        CatalogWriter.saveCategories(dir, List.of(new Category("magie", CatalogText.of("Magie", "Magic"), 2, "minecraft:stick")));
        assertEquals("Magic", CatalogLoader.load(dir).catalog().categories().get(0).name().resolve("en_us"));
    }

    @Test void leChampMarketSeLit() {
        Article a = load("[{\"id\":\"fer\",\"item\":\"minecraft:iron_ingot\",\"sellPrice\":200,\"category\":\"materiaux\","
                + "\"market\":{\"referenceVolume\":4000,\"floorPercent\":40}}]").article("fer").orElseThrow();
        ArticleMarket m = a.market().orElseThrow();
        assertEquals(OptionalLong.of(4000), m.referenceVolume());
        assertEquals(OptionalInt.empty(), m.recoveryPercentPerHour());
        assertEquals(OptionalInt.of(40), m.floorPercent());
        assertEquals(false, m.disabled());
    }
}
