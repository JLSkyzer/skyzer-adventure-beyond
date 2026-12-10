package fr.eriniumgroup.skyzer.spawn.tavern;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TavernMusicTest {

    @Test
    void laSalleEstCouverteEtPasLaPlace() {
        assertTrue(TavernMusic.inRoom(BlockPos.ZERO));
        assertTrue(TavernMusic.inRoom(new BlockPos(-12, 0, -13)));
        assertTrue(TavernMusic.inRoom(new BlockPos(6, 11, 1)));
        assertFalse(TavernMusic.inRoom(new BlockPos(7, 0, 0)), "terrasse côté place");
        assertFalse(TavernMusic.inRoom(new BlockPos(0, 0, 2)), "devant le mur sud");
        assertFalse(TavernMusic.inRoom(new BlockPos(0, -2, 0)), "sous le sol");
    }

    @Test
    void chaqueMorceauEstLivre() {
        for (TavernMusic.Track t : TavernMusic.TRACKS) {
            assertNotNull(getClass().getResource("/assets/skyzer_beyond/sounds/music/" + t.name() + ".ogg"), t.name());
        }
    }
}
