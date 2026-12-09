package fr.eriniumgroup.skyzer.core.persistence;

import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class SkyzerDataFilesTest {
    @Test void absentDonneVide(@TempDir Path d) throws IOException {
        assertTrue(SkyzerDataFiles.read(d.resolve("probe.dat")).isEmpty());
        try (Stream<Path> s = Files.list(d)) {
            assertEquals(0, s.count());
        }
    }

    @Test void allerRetour(@TempDir Path d) throws IOException {
        CompoundTag data = new CompoundTag();
        data.putInt("counter", 7);
        data.putString("name", "Éclat ⟡");
        CompoundTag root = new CompoundTag();
        root.putInt("DataVersion", 3465);
        root.put("data", data);
        SkyzerDataFiles.write(d.resolve("probe.dat"), root);
        assertEquals(root, SkyzerDataFiles.read(d.resolve("probe.dat")).orElseThrow());
    }

    @Test void aucunTemporaireApresEcriture(@TempDir Path d) throws IOException {
        CompoundTag root = new CompoundTag();
        root.put("data", new CompoundTag());
        for (int i = 0; i < 20; i++) {
            SkyzerDataFiles.write(d.resolve("probe.dat"), root);
        }
        try (Stream<Path> s = Files.list(d)) {
            assertEquals(List.of(d.resolve("probe.dat")), s.toList());
        }
    }

    @Test void fichierIllisibleMisDeCote(@TempDir Path d) throws IOException {
        byte[] octets = "pas du nbt".getBytes(StandardCharsets.UTF_8);
        Files.write(d.resolve("probe.dat"), octets);
        assertTrue(SkyzerDataFiles.read(d.resolve("probe.dat")).isEmpty());
        assertFalse(Files.exists(d.resolve("probe.dat")));
        try (Stream<Path> s = Files.list(d)) {
            List<Path> l = s.toList();
            assertEquals(1, l.size());
            assertTrue(l.get(0).getFileName().toString().startsWith("probe.dat.illisible-"));
            assertArrayEquals(octets, Files.readAllBytes(l.get(0)));
        }
    }
}
