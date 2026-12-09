package fr.eriniumgroup.skyzer.shop.catalog;

import fr.eriniumgroup.skyzer.core.persistence.JsonFiles;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Réécriture des JSON par l'éditeur du staff. Atomique ; un fichier illisible n'est jamais écrasé (l'écriture est
 * refusée par {@link IOException}).
 */
public final class CatalogWriter {

    private CatalogWriter() {}

    /** Écrit l'article dans {@code articles/<catégorie>.json} et le retire de tout autre fichier. */
    public static void saveArticle(Path dir, Article a) throws IOException {
        Path target = dir.resolve("articles").resolve(a.category() + ".json");
        for (Path file : CatalogLoader.articleFiles(dir)) {
            if (!file.equals(target) && !file.toAbsolutePath().equals(target.toAbsolutePath())) {
                removeFrom(file, a.id());
            }
        }
        List<Article> list = readOrEmpty(target);
        boolean replaced = false;
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).id().equals(a.id())) {
                list.set(i, a);
                replaced = true;
            }
        }
        if (!replaced) {
            list.add(a);
        }
        JsonFiles.write(target, CatalogLoader.ARTICLES, list);
    }

    public static void deleteArticle(Path dir, String id) throws IOException {
        for (Path file : CatalogLoader.articleFiles(dir)) {
            removeFrom(file, id);
        }
    }

    public static void saveCategories(Path dir, List<Category> categories) throws IOException {
        JsonFiles.write(dir.resolve("categories.json"), CatalogLoader.CATEGORIES, List.copyOf(categories));
    }

    private static void removeFrom(Path file, String id) throws IOException {
        List<Article> list = readOrEmpty(file);
        if (list.removeIf(x -> x.id().equals(id))) {
            JsonFiles.write(file, CatalogLoader.ARTICLES, list);
        }
    }

    private static List<Article> readOrEmpty(Path file) throws IOException {
        if (!Files.isRegularFile(file)) {
            return new ArrayList<>();
        }
        Optional<List<Article>> read = JsonFiles.read(file, CatalogLoader.ARTICLES);
        if (read.isEmpty()) {
            throw new IOException("fichier du catalogue illisible, non réécrit : " + file.getFileName());
        }
        return new ArrayList<>(read.get());
    }
}
