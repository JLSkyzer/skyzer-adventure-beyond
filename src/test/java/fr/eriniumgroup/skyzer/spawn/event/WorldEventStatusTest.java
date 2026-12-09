package fr.eriniumgroup.skyzer.spawn.event;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class WorldEventStatusTest {

    @Test
    void imminentA6000CalmeA6001() {
        assertEquals(WorldEventStatus.State.IMMINENT, WorldEventStatus.of(false, 6_000, 0));
        assertEquals(WorldEventStatus.State.CALM, WorldEventStatus.of(false, 6_001, 0));
        assertEquals(WorldEventStatus.State.CALM, WorldEventStatus.of(false, 0, 0));
        assertEquals(WorldEventStatus.State.RUNNING, WorldEventStatus.of(true, 9_999, 0));
    }

    @Test
    void overallPrendLePlusFort() {
        var calme = new WorldEventStatus("a", "overworld", WorldEventStatus.State.CALM, 9_000);
        var imminent = new WorldEventStatus("b", "overworld", WorldEventStatus.State.IMMINENT, 100);
        var running = new WorldEventStatus("c", "overworld", WorldEventStatus.State.RUNNING, 0);
        assertEquals(WorldEventStatus.State.CALM, WorldEventStatus.overall(List.of()));
        assertEquals(WorldEventStatus.State.IMMINENT, WorldEventStatus.overall(List.of(calme, imminent)));
        assertEquals(WorldEventStatus.State.RUNNING, WorldEventStatus.overall(List.of(calme, imminent, running)));
    }
}
