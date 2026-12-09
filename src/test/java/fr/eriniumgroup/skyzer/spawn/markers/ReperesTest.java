package fr.eriniumgroup.skyzer.spawn.markers;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ReperesTest {

    @Test
    void lecture() {
        List<Reperes.Repere> r = Reperes.bundled();
        assertEquals(29, r.size());
        assertEquals(4, r.stream().filter(x -> x.bloc().equals("skyzer_beyond:borne")).count());
        assertEquals(4, r.stream().filter(x -> x.bloc().equals("skyzer_beyond:sentinelle")).count());
        assertEquals(new BlockPos(0, 2, -40), r.stream().filter(x -> x.bloc().equals("skyzer_beyond:comptoir")).findFirst().orElseThrow().pos());
    }
}
