package fr.eriniumgroup.skyzer.actionlog.store;

import fr.eriniumgroup.skyzer.actionlog.ActionRecord;
import fr.eriniumgroup.skyzer.actionlog.ActionType;
import fr.eriniumgroup.skyzer.actionlog.Regions;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ActionLogStoreTest {

    private static final String OVERWORLD = "minecraft:overworld";
    private static final LocalDate DAY = LocalDate.of(1970, 1, 1);

    @TempDir Path dir;

    private ActionLogStore store() {
        return new ActionLogStore(dir, ZoneOffset.UTC);
    }

    private static ActionRecord at(long time, int x) {
        return new ActionRecord(time, ActionType.BLOCK_BREAK, x, 64, 0, null, "Steve", "minecraft:stone", 1, "");
    }

    private static StoreQuery all() {
        return new StoreQuery(null, 0, 86_399_999L, null, r -> true);
    }

    @Test void ecritureEtLectureParRegion() throws IOException {
        ActionLogStore s = store();
        long a = Regions.key(0, 0), b = Regions.key(600, 0);
        s.append(OVERWORLD, DAY, a, List.of(at(1000, 1)));
        s.append(OVERWORLD, DAY, b, List.of(at(2000, 600)));
        s.append(OVERWORLD, DAY, a, List.of(at(3000, 2)));
        List<ActionRecord> found = s.read(new StoreQuery(OVERWORLD, 0, 86_399_999L,
                new LongOpenHashSet(new long[]{a}), r -> true), 100);
        assertEquals(List.of(at(3000, 2), at(1000, 1)), found);
        assertEquals(List.of(at(3000, 2)), s.read(all(), 1));
        s.close();
    }

    @Test void filtreTemporelParIndex() throws IOException {
        ActionLogStore s = store();
        s.append(OVERWORLD, DAY, 0, List.of(at(1000, 1), at(2000, 1)));
        s.append(OVERWORLD, DAY, 0, List.of(at(5000, 2), at(6000, 2)));
        int before = Segment.DECODED.get();
        List<ActionRecord> found = s.read(new StoreQuery(null, 4000, 7000, null, r -> true), 100);
        assertEquals(2, found.size());
        assertEquals(1, Segment.DECODED.get() - before);
        s.close();
    }

    @Test void segmentTronqueIgnore() throws IOException {
        ActionLogStore s = store();
        s.append(OVERWORLD, DAY, 0, List.of(at(1000, 1)));
        s.append(OVERWORLD, DAY, 0, List.of(at(2000, 2)));
        s.close();
        Path data = dir.resolve("minecraft/overworld/" + DAY + ".dat");
        try (FileChannel c = FileChannel.open(data, StandardOpenOption.WRITE)) {
            c.truncate(c.size() - 10);
        }
        assertEquals(List.of(at(1000, 1)), store().read(all(), 100));
    }

    @Test void indexInterrompuRetailleAvantDAjouter() throws IOException {
        ActionLogStore s = store();
        s.append(OVERWORLD, DAY, 0, List.of(at(1000, 1)));
        s.close();
        Files.write(dir.resolve("minecraft/overworld/" + DAY + ".idx"), new byte[7], StandardOpenOption.APPEND);
        ActionLogStore again = store();
        again.append(OVERWORLD, DAY, 0, List.of(at(2000, 2)));
        assertEquals(List.of(at(2000, 2), at(1000, 1)), again.read(all(), 100));
        again.close();
    }

    @Test void purgeTrenteJours() throws IOException {
        ActionLogStore s = store();
        LocalDate today = LocalDate.of(2026, 12, 9);
        for (int age : new int[]{31, 30, 1}) {
            s.append(OVERWORLD, today.minusDays(age), 0, List.of(at(age, age)));
        }
        assertEquals(1, s.purge(today, 30));
        Path world = dir.resolve("minecraft/overworld");
        assertTrue(Files.notExists(world.resolve(today.minusDays(31) + ".dat")));
        assertTrue(Files.notExists(world.resolve(today.minusDays(31) + ".idx")));
        assertTrue(Files.exists(world.resolve(today.minusDays(30) + ".dat")));
        assertTrue(Files.exists(world.resolve(today.minusDays(1) + ".idx")));
        s.close();
    }

    @Test void jourEtDimensionSepares() throws IOException {
        ActionLogStore s = store();
        s.append("minecraft:the_nether", DAY, 0, List.of(at(1000, 1)));
        s.append(OVERWORLD, DAY, 0, List.of(at(2000, 2)));
        assertTrue(Files.exists(dir.resolve("minecraft/the_nether/" + DAY + ".dat")));
        List<ActionLogStore.Hit> hits = s.readHits(all(), 10);
        assertEquals(List.of(OVERWORLD, "minecraft:the_nether"), hits.stream().map(ActionLogStore.Hit::dimId).toList());
        assertEquals(1, s.read(new StoreQuery("minecraft:the_nether", 0, 86_399_999L, null, r -> true), 10).size());
        s.close();
    }
}
