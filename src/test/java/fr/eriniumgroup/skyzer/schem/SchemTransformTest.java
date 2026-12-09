package fr.eriniumgroup.skyzer.schem;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SchemTransformTest {

    @Test
    void rotations() {
        BlockPos p = new BlockPos(1, 0, 2);
        assertEquals(new BlockPos(-2, 0, 1), SchemTransform.apply(p, Rotation.CLOCKWISE_90, Mirror.NONE));
        assertEquals(new BlockPos(-1, 0, -2), SchemTransform.apply(p, Rotation.CLOCKWISE_180, Mirror.NONE));
        assertEquals(new BlockPos(2, 0, -1), SchemTransform.apply(p, Rotation.COUNTERCLOCKWISE_90, Mirror.NONE));
        assertEquals(p, SchemTransform.apply(p, Rotation.NONE, Mirror.NONE));
    }

    @Test
    void miroirAvantRotation() {
        assertEquals(new BlockPos(-2, 0, -1), SchemTransform.apply(new BlockPos(1, 0, 2), Rotation.CLOCKWISE_90, Mirror.FRONT_BACK));
    }

    @Test
    void boiteDuSpawnSansRotation() throws IOException {
        try (InputStream in = SchemTransformTest.class.getResourceAsStream("/assets/skyzer_beyond/schem/spawn_seuil_des_eveilles.schem")) {
            SchemFile spawn = SchemReader.read(in);
            BoundingBox b = SchemTransform.bounds(spawn, new BlockPos(0, 64, 0), Rotation.NONE, Mirror.NONE);
            assertEquals(new BlockPos(-66, 58, -66), new BlockPos(b.minX(), b.minY(), b.minZ()));
            assertEquals(new BlockPos(66, 111, 66), new BlockPos(b.maxX(), b.maxY(), b.maxZ()));
        }
    }
}
