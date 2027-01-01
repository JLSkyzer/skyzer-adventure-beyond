package fr.eriniumgroup.skyzer.core.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class DataDirTest {

    private static java.io.InputStream open(String content) {
        return new ByteArrayInputStream(content.getBytes(StandardCharsets.UTF_8));
    }

    @Test void copieLesFichiersAbsents(@TempDir Path root) throws IOException {
        int n = DataDir.copyMissing(root, List.of("LISEZMOI.txt", "shop/a.json"), e -> open("contenu:" + e));
        assertEquals(2, n);
        assertEquals("contenu:LISEZMOI.txt", Files.readString(root.resolve("LISEZMOI.txt")));
        assertEquals("contenu:shop/a.json", Files.readString(root.resolve("shop/a.json")));
    }

    @Test void nEcraseJamaisUnFichierExistant(@TempDir Path root) throws IOException {
        Files.createDirectories(root.resolve("shop"));
        Files.writeString(root.resolve("shop/a.json"), "MAIN");
        assertEquals(0, DataDir.copyMissing(root, List.of("shop/a.json"), e -> open("AUTRE")));
        assertEquals("MAIN", Files.readString(root.resolve("shop/a.json")));
    }

    @Test void tientLesNoticesAJour(@TempDir Path root) throws IOException {
        Files.createDirectories(root.resolve("shop"));
        Files.writeString(root.resolve("LISEZMOI.txt"), "ancienne");
        List<String> entries = List.of("LISEZMOI.txt", "shop/LISEZMOI.md");
        assertEquals(2, DataDir.copyMissing(root, entries, e -> open("nouvelle")));
        assertEquals("nouvelle", Files.readString(root.resolve("LISEZMOI.txt")));
        assertEquals(0, DataDir.copyMissing(root, entries, e -> open("nouvelle")));
    }

    private static void pose(Path root, String content) throws IOException {
        DataDir.copyMissing(root, List.of("chronicles/chapters/a/chapter.json", "chronicles/chapters/b/chapter.json"), e -> open(content));
    }

    @Test void metAJourCeQuiNAPasEteTouche(@TempDir Path root) throws IOException {
        Path a = root.resolve("chronicles/chapters/a/chapter.json"), b = root.resolve("chronicles/chapters/b/chapter.json");
        pose(root, "v1");
        Files.writeString(b, "MAIN");
        pose(root, "v2");
        assertEquals("v2", Files.readString(a));
        assertEquals("MAIN", Files.readString(b));
    }

    @Test void unContenuSupprimeNeRevientPas(@TempDir Path root) throws IOException {
        Path a = root.resolve("chronicles/chapters/a/chapter.json"), b = root.resolve("chronicles/chapters/b/chapter.json");
        pose(root, "v1");
        Files.delete(a);
        pose(root, "v2");
        assertFalse(Files.exists(a));
        assertTrue(Files.exists(b));
    }

    private static final String TABLE = "chronicles/reward_tables/t.json", QUEST = "chronicles/chapters/a/quests/q.json";

    @Test void retireLaDemonstrationQuiNEstPlusLivree(@TempDir Path root) throws IOException {
        pose(root, "v1");
        DataDir.copyMissing(root, List.of(QUEST, TABLE, "chronicles/groups.json"), e -> open("v1"));
        Path mine = root.resolve("chronicles/chapters/mien/chapter.json");
        Files.createDirectories(mine.getParent());
        Files.writeString(mine, "MAIN");
        assertEquals(4, DataDir.withdraw(root, List.of("chronicles/groups.json")));
        assertFalse(Files.exists(root.resolve("chronicles/chapters/a")));
        assertFalse(Files.exists(root.resolve(TABLE)));
        assertTrue(Files.exists(root.resolve("chronicles/groups.json")));
        assertEquals("MAIN", Files.readString(mine));
        assertEquals(0, DataDir.withdraw(root, List.of("chronicles/groups.json")));
    }

    @Test void gardeEnEntierUnChapitreRetouche(@TempDir Path root) throws IOException {
        pose(root, "v1");
        DataDir.copyMissing(root, List.of(QUEST, TABLE), e -> open("v1"));
        Files.writeString(root.resolve(QUEST), "{\"table\":\"t\"}");
        Files.writeString(root.resolve("chronicles/chapters/b/ajout.json"), "MAIN");
        assertEquals(0, DataDir.withdraw(root, List.of()));
        assertTrue(Files.exists(root.resolve("chronicles/chapters/a/chapter.json")));
        assertTrue(Files.exists(root.resolve("chronicles/chapters/b/chapter.json")));
        assertTrue(Files.exists(root.resolve(TABLE)));
    }

    @Test void refuseLesCheminsQuiSortent(@TempDir Path root) throws IOException {
        Path parent = root.resolve("sous");
        Files.createDirectories(parent);
        int n = DataDir.copyMissing(parent, List.of("../x.txt", "/abs.txt", "a\\b.txt", "c:x.txt", ""), e -> open("x"));
        assertEquals(0, n);
        try (Stream<Path> s = Files.list(root)) {
            assertEquals(1, s.count()); // seulement "sous"
        }
        try (Stream<Path> s = Files.list(parent)) {
            assertEquals(0, s.count());
        }
    }

    @Test void ofRefuseUnNomInvalide() {
        assertThrows(IllegalArgumentException.class, () -> DataDir.of("Shop"));
        assertThrows(IllegalArgumentException.class, () -> DataDir.of("../x"));
    }
}
