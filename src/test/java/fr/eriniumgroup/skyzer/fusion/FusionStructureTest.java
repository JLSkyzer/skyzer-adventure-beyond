package fr.eriniumgroup.skyzer.fusion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FusionStructureTest {

    private static final BlockPos CORE = new BlockPos(0, 0, 0);
    private static final BlockPos CENTER = new BlockPos(0, 0, 1);

    /** Noyau tourné vers le nord : le cube s'étend vers le sud. */
    private static Map<BlockPos, PartKind> cube() {
        Map<BlockPos, PartKind> m = new HashMap<>();
        for (BlockPos p : BlockPos.betweenClosed(-1, -1, 0, 1, 1, 2)) {
            m.put(p.immutable(), PartKind.CASING);
        }
        m.put(CENTER, PartKind.AIR);
        m.put(CORE, PartKind.CORE);
        m.put(CENTER.east(), PartKind.MANA_PORT);
        m.put(CENTER.west(), PartKind.ENERGY_PORT);
        m.put(CENTER.above(), PartKind.KINETIC_PORT);
        m.put(CENTER.below(), PartKind.ITEM_PORT);
        return m;
    }

    private static FusionStructure.Result check(Map<BlockPos, PartKind> m) {
        return FusionStructure.validate(p -> m.getOrDefault(p, PartKind.OTHER), CORE, Direction.NORTH);
    }

    @Test
    void cubeCompletForme() {
        FusionStructure.Result r = check(cube());
        assertTrue(r.formed());
        assertEquals(4, r.ports().size());
    }

    @Test
    void portDEnergieManquant() {
        Map<BlockPos, PartKind> m = cube();
        m.put(CENTER.west(), PartKind.FRAME);
        FusionStructure.Result r = check(m);
        assertFalse(r.formed());
        assertEquals(Set.of(PartKind.ENERGY_PORT), r.missing());
    }

    @Test
    void coinOuCentreIncorrect() {
        Map<BlockPos, PartKind> m = cube();
        m.put(new BlockPos(1, 1, 0), PartKind.OTHER);
        m.put(CENTER, PartKind.CASING);
        FusionStructure.Result r = check(m);
        assertFalse(r.formed());
        assertEquals(2, r.wrong().size());
    }

    @Test
    void troisPortsDObjetsRefuses() {
        Map<BlockPos, PartKind> m = cube();
        m.put(CENTER.south(), PartKind.ITEM_PORT);
        m.put(CENTER.above(), PartKind.ITEM_PORT);
        m.put(CENTER.west(), PartKind.ITEM_PORT);
        assertFalse(check(m).formed());
    }
}
