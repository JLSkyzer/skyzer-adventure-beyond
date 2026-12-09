package fr.eriniumgroup.skyzer.spawn;

import fr.eriniumgroup.skyzer.spawn.site.SiteResult;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SpawnStateTest {

    @Test
    void allerRetourNbt() {
        SpawnState s = new SpawnState();
        s.chooseSite(new SiteResult(160, -240, 71, 4, true, false, "ok"));
        s.markPlaced(1234L);
        SpawnState back = SpawnState.load(s.save(new CompoundTag()));
        assertEquals(SpawnState.Phase.PLACED, back.phase());
        assertEquals(new BlockPos(160, 71, -240), back.anchor());
        assertEquals(1234L, back.placedAt());
        assertEquals(4, back.site().relief());
        assertTrue(back.site().valid());
    }

    @Test
    void reprendApresCrash() {
        SpawnState s = new SpawnState();
        s.chooseSite(new SiteResult(-32, 48, 66, 11, false, false, "relief 31"));
        SpawnState back = SpawnState.load(s.save(new CompoundTag()));
        assertEquals(SpawnState.Phase.SITE_CHOSEN, back.phase());
        assertEquals(new BlockPos(-32, 66, 48), back.anchor());
        assertEquals("relief 31", back.site().reason());
    }

    @Test
    void phaseInconnueRevientAAucune() {
        CompoundTag t = new CompoundTag();
        t.putString("Phase", "???");
        assertEquals(SpawnState.Phase.NONE, SpawnState.load(t).phase());
    }
}
