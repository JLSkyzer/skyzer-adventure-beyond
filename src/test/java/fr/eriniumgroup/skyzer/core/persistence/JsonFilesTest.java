package fr.eriniumgroup.skyzer.core.persistence;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class JsonFilesTest {
    record Sample(String name, int count) {
        static final Codec<Sample> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("name").forGetter(Sample::name),
                Codec.INT.fieldOf("count").forGetter(Sample::count)).apply(i, Sample::new));
    }

    @Test void absentDonneVide(@TempDir Path d) {
        assertTrue(JsonFiles.read(d.resolve("x.json"), Sample.CODEC).isEmpty());
    }

    @Test void allerRetour(@TempDir Path d) throws IOException {
        Path f = d.resolve("x.json");
        JsonFiles.write(f, Sample.CODEC, new Sample("fer", 64));
        assertEquals(Optional.of(new Sample("fer", 64)), JsonFiles.read(f, Sample.CODEC));
    }

    @Test void fichierInvalideJamaisReecrit(@TempDir Path d) throws IOException {
        Path f = d.resolve("x.json");
        byte[] octets = "{ \"name\": \"fer\", ".getBytes(StandardCharsets.UTF_8);
        Files.write(f, octets);
        var t = Files.getLastModifiedTime(f);
        assertTrue(JsonFiles.read(f, Sample.CODEC).isEmpty());
        assertArrayEquals(octets, Files.readAllBytes(f));
        assertEquals(t, Files.getLastModifiedTime(f));
    }

    @Test void codecEnErreurJamaisReecrit(@TempDir Path d) throws IOException {
        Path f = d.resolve("x.json");
        byte[] octets = "{\"name\": 5}".getBytes(StandardCharsets.UTF_8);
        Files.write(f, octets);
        assertTrue(JsonFiles.read(f, Sample.CODEC).isEmpty());
        assertArrayEquals(octets, Files.readAllBytes(f));
    }

    @Test void accepteUnBomUtf8(@TempDir Path d) throws IOException {
        Path f = d.resolve("x.json");
        byte[] json = "{\"name\":\"or\",\"count\":1}".getBytes(StandardCharsets.UTF_8);
        byte[] all = new byte[json.length + 3];
        all[0] = (byte) 0xEF; all[1] = (byte) 0xBB; all[2] = (byte) 0xBF;
        System.arraycopy(json, 0, all, 3, json.length);
        Files.write(f, all);
        assertEquals(Optional.of(new Sample("or", 1)), JsonFiles.read(f, Sample.CODEC));
    }
}
