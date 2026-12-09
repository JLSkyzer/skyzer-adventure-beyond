package fr.eriniumgroup.skyzer.schem;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;

class SchemReaderTest {

    private static InputStream res(String path) {
        InputStream in = SchemReaderTest.class.getResourceAsStream(path);
        assertNotNull(in, path);
        return in;
    }

    private static int compter(SchemFile f, String bloc) {
        int n = 0;
        for (int y = 0; y < f.height(); y++) {
            for (int z = 0; z < f.length(); z++) {
                for (int x = 0; x < f.width(); x++) {
                    if (f.stateStringAt(x, y, z).equals(bloc)) {
                        n++;
                    }
                }
            }
        }
        return n;
    }

    private static byte[] ecrire(CompoundTag root) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        NbtIo.writeCompressed(root, out);
        return out.toByteArray();
    }

    private static CompoundTag mini() throws IOException {
        return NbtIo.readCompressed(res("/assets/skyzer_beyond/schem/test/mini_v2.schem"));
    }

    @Test
    void leVraiSpawnSeLit() throws IOException {
        SchemFile f = SchemReader.read(res("/assets/skyzer_beyond/schem/spawn_seuil_des_eveilles.schem"));
        assertEquals(2, f.version());
        assertEquals(3465, f.dataVersion());
        assertEquals(133, f.width());
        assertEquals(54, f.height());
        assertEquals(133, f.length());
        assertEquals(new BlockPos(-66, -6, -66), f.offset());
        assertEquals(6, f.metadata().getInt("SkyzerSolY"));
        assertEquals(128, f.palette().size());
        assertEquals(13, compter(f, "minecraft:lodestone"));
        assertEquals(679_465, compter(f, "minecraft:air"));
        assertEquals(156_624, compter(f, "minecraft:structure_void"));
        assertEquals("minecraft:lodestone", f.stateStringAt(66, 8, 26));
        assertTrue(f.blockEntities().isEmpty());
    }

    @Test
    void v2EtV3DonnentLeMemeContenu() throws IOException {
        SchemFile a = SchemReader.read(res("/assets/skyzer_beyond/schem/test/mini_v2.schem"));
        SchemFile b = SchemReader.read(res("/assets/skyzer_beyond/schem/test/mini_v3.schem"));
        assertEquals(2, a.version());
        assertEquals(3, b.version());
        assertEquals(new BlockPos(-1, 0, -1), a.offset());
        assertEquals(a.offset(), b.offset());
        for (int y = 0; y < 3; y++) {
            for (int z = 0; z < 3; z++) {
                for (int x = 0; x < 3; x++) {
                    assertEquals(a.stateStringAt(x, y, z), b.stateStringAt(x, y, z), x + "," + y + "," + z);
                }
            }
        }
        assertEquals("minecraft:lodestone", a.stateStringAt(1, 0, 1));
        assertTrue(a.stateStringAt(2, 1, 0).startsWith("minecraft:chest"));
        assertEquals("minecraft:structure_void", a.stateStringAt(2, 1, 2));
        for (SchemFile f : new SchemFile[]{a, b}) {
            assertEquals(1, f.blockEntities().size());
            SchemBlockEntity be = f.blockEntities().get(0);
            assertEquals(new BlockPos(2, 1, 0), be.pos());
            assertEquals("minecraft:chest", be.id());
            assertEquals("minecraft:diamond", be.data().getList("Items", Tag.TAG_COMPOUND).getCompound(0).getString("id"));
            assertEquals(1, f.entities().size());
            assertEquals("minecraft:armor_stand", f.entities().get(0).id());
            assertEquals(1.5, f.entities().get(0).pos().x);
            assertEquals(1, f.markers().size());
            assertEquals("test", f.markers().get(0).type());
            assertEquals(new BlockPos(1, 1, 1), f.markers().get(0).pos());
            assertEquals("v", f.markers().get(0).data().getString("k"));
        }
    }

    @Test
    void weOffsetPrioritaire() throws IOException {
        CompoundTag root = mini();
        CompoundTag meta = root.getCompound("Metadata");
        meta.putInt("WEOffsetX", -5);
        meta.putInt("WEOffsetY", 0);
        meta.putInt("WEOffsetZ", -5);
        root.put("Metadata", meta);
        SchemFile f = SchemReader.read(new ByteArrayInputStream(ecrire(root)));
        assertEquals(new BlockPos(-5, 0, -5), f.offset());
    }

    @Test
    void versionInconnueRefusee() throws IOException {
        CompoundTag root = mini();
        root.putInt("Version", 4);
        SchemFormatException e = assertThrows(SchemFormatException.class, () -> SchemReader.read(new ByteArrayInputStream(ecrire(root))));
        assertTrue(e.getMessage().contains("Version"), e.getMessage());
    }

    @Test
    void tronqueRefuse() throws IOException {
        byte[] all = res("/assets/skyzer_beyond/schem/test/mini_v2.schem").readAllBytes();
        byte[] cut = Arrays.copyOf(all, 100);
        assertThrows(SchemFormatException.class, () -> SchemReader.read(new ByteArrayInputStream(cut)));
    }

    @Test
    void blockDataDeMauvaiseLongueur() throws IOException {
        CompoundTag root = mini();
        byte[] d = root.getByteArray("BlockData");
        root.putByteArray("BlockData", Arrays.copyOf(d, d.length - 1));
        SchemFormatException e = assertThrows(SchemFormatException.class, () -> SchemReader.read(new ByteArrayInputStream(ecrire(root))));
        assertTrue(e.getMessage().contains("BlockData"), e.getMessage());
    }
}
