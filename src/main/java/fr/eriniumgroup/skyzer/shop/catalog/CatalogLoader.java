package fr.eriniumgroup.skyzer.shop.catalog;

import com.mojang.serialization.Codec;
import fr.eriniumgroup.skyzer.core.persistence.JsonFiles;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Lit {@code categories.json} et {@code articles/*.json}. Un fichier invalide est signalé et ignoré, jamais réécrit
 * (§15) ; un id en double garde le premier (fichiers lus par ordre alphabétique).
 */
public final class CatalogLoader {

    static final Codec<List<Category>> CATEGORIES = Category.CODEC.listOf();
    static final Codec<List<Article>> ARTICLES = Article.CODEC.listOf();

    private CatalogLoader() {}

    public static LoadReport load(Path dir) {
        List<String> warnings = new ArrayList<>();
        List<Category> categories = new ArrayList<>();
        Path catFile = dir.resolve("categories.json");
        if (Files.isRegularFile(catFile)) {
            Optional<List<Category>> read = JsonFiles.read(catFile, CATEGORIES);
            if (read.isPresent()) {
                Set<String> seen = new LinkedHashSet<>();
                for (Category c : read.get()) {
                    if (seen.add(c.id())) {
                        categories.add(c);
                    } else {
                        warnings.add("categories.json : catégorie en double '" + c.id() + "', la première est gardée");
                    }
                }
            } else {
                warnings.add("categories.json : fichier invalide, ignoré");
            }
        }
        List<Article> articles = new ArrayList<>();
        Set<String> ids = new LinkedHashSet<>();
        for (Path file : articleFiles(dir)) {
            Optional<List<Article>> read = JsonFiles.read(file, ARTICLES);
            if (read.isEmpty()) {
                warnings.add("articles/" + file.getFileName() + " : fichier invalide, ignoré");
                continue;
            }
            for (Article a : read.get()) {
                if (ids.add(a.id())) {
                    articles.add(a);
                } else {
                    warnings.add("articles/" + file.getFileName() + " : article en double '" + a.id() + "', le premier est gardé");
                }
            }
        }
        ShopCatalog catalog = new ShopCatalog(categories, articles);
        for (Article a : catalog.articles()) {
            Article paid = catalog.buyback(a);
            if (paid != a) {
                warnings.add("article '" + a.id() + "' : rachat (" + a.sellPrice().getAsLong()
                        + ") supérieur au prix d'achat du même objet, plafonné à " + paid.sellPrice().getAsLong());
            }
        }
        return new LoadReport(catalog, List.copyOf(warnings));
    }

    /** Fichiers {@code articles/*.json}, par ordre alphabétique. */
    static List<Path> articleFiles(Path dir) {
        Path articlesDir = dir.resolve("articles");
        if (!Files.isDirectory(articlesDir)) {
            return List.of();
        }
        try (Stream<Path> s = Files.list(articlesDir)) {
            return s.filter(p -> Files.isRegularFile(p) && p.getFileName().toString().endsWith(".json"))
                    .sorted().toList();
        } catch (IOException e) {
            return List.of();
        }
    }
}
