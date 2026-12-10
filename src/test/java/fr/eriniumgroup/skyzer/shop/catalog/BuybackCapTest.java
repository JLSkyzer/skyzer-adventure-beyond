package fr.eriniumgroup.skyzer.shop.catalog;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BuybackCapTest {

    @TempDir Path dir;

    private static Article article(String id, ItemMatch match, Long buy, Long sell, Integer mark) {
        Optional<CompoundTag> nbt = Optional.ofNullable(mark).map(m -> {
            CompoundTag t = new CompoundTag();
            t.putInt("m", m);
            return t;
        });
        return new Article(id, new ResourceLocation("iron_ingot"), nbt, match,
                buy == null ? OptionalLong.empty() : OptionalLong.of(buy),
                sell == null ? OptionalLong.empty() : OptionalLong.of(sell), OptionalLong.empty(), OptionalInt.empty(),
                Optional.empty(), "materiaux", 0, CatalogText.EMPTY, CatalogText.EMPTY, false, false);
    }

    private static ShopCatalog catalog(Article... a) {
        return new ShopCatalog(List.of(), List.of(a));
    }

    @Test void unRachatCoherentResteTelQuel() {
        Article a = article("a", ItemMatch.ID, 300L, 300L, null);
        assertSame(a, catalog(a).buyback(a));
    }

    @Test void leRachatEstPlafonneAuPrixDAchatDeLArticle() {
        Article a = article("a", ItemMatch.ID, 300L, 600L, null);
        assertEquals(300, catalog(a).buyback(a).sellPrice().getAsLong());
    }

    @Test void unAutreArticleDuMemeObjetPlafonneAussi() {
        Article achat = article("achat", ItemMatch.STRICT, 100L, null, null);
        Article rachat = article("rachat", ItemMatch.ID, null, 600L, null);
        assertEquals(100, catalog(achat, rachat).buyback(rachat).sellPrice().getAsLong());
    }

    @Test void uneVarianteQueLeRachatRefuseNePlafonnePas() {
        Article achat = article("achat", ItemMatch.STRICT, 100L, null, 1);
        Article rachat = article("rachat", ItemMatch.STRICT, 900L, 600L, 2);
        assertSame(rachat, catalog(achat, rachat).buyback(rachat));
        assertFalse(catalog(achat).wouldProfit(rachat));
    }

    @Test void lEnregistrementDetecteLArbitrageDansLesDeuxSens() {
        ShopCatalog c = catalog(article("base", ItemMatch.ID, 500L, 200L, null));
        assertTrue(c.wouldProfit(article("cher", ItemMatch.ID, null, 600L, null)));
        assertTrue(c.wouldProfit(article("brade", ItemMatch.ID, 100L, null, null)));
        assertFalse(c.wouldProfit(article("juste", ItemMatch.ID, 200L, 500L - 300L, null)));
        // remplacer l'article lui-même : son ancienne version ne compte pas
        assertFalse(c.wouldProfit(article("base", ItemMatch.ID, 100L, 50L, null)));
    }

    @Test void unFichierIncoherentEstSignale() throws IOException {
        Files.createDirectories(dir.resolve("articles"));
        Files.writeString(dir.resolve("articles/x.json"), """
                [{"id":"a","item":"minecraft:iron_ingot","category":"c","buyPrice":300,"sellPrice":600}]
                """, StandardCharsets.UTF_8);
        LoadReport r = CatalogLoader.load(dir);
        assertTrue(r.warnings().stream().anyMatch(w -> w.contains("'a'") && w.contains("300")), r.warnings().toString());
        Article a = r.catalog().article("a").orElseThrow();
        assertEquals(300, r.catalog().buyback(a).sellPrice().getAsLong());
    }
}
