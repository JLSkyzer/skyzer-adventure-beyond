package fr.eriniumgroup.skyzer.core.persistence;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AtomicFilesTest {
    @Test void ecritPuisRelit(@TempDir Path d) throws IOException {
        Path f = d.resolve("a.txt");
        AtomicFiles.write(f, "Éclats ⟡ 1 234,50");
        assertEquals("Éclats ⟡ 1 234,50", Files.readString(f));
    }

    @Test void remplaceUnFichierExistant(@TempDir Path d) throws IOException {
        Path f = d.resolve("a.txt");
        AtomicFiles.write(f, "un");
        AtomicFiles.write(f, "deux");
        assertEquals("deux", Files.readString(f));
    }

    @Test void neLaisseAucunTemporaire(@TempDir Path d) throws IOException {
        Path f = d.resolve("a.txt");
        for (int i = 0; i < 20; i++) {
            AtomicFiles.write(f, "v" + i);
        }
        try (Stream<Path> s = Files.list(d)) {
            assertEquals(List.of(f), s.toList());
        }
    }

    @Test void creeLeDossierParent(@TempDir Path d) throws IOException {
        Path f = d.resolve("a/b/c.json");
        AtomicFiles.write(f, "{}");
        assertEquals("{}", Files.readString(f));
    }
}
