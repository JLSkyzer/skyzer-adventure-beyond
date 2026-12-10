package fr.eriniumgroup.skyzer.world.ruin;

import fr.eriniumgroup.skyzer.schem.SchemMarkers;
import fr.eriniumgroup.skyzer.world.sentinel.SentinelMarker;

/** Poignées des repères des Ruines. {@code arena_core} appartient à M15. */
public final class RuinMarkers {

    private RuinMarkers() {}

    public static void register() {
        SchemMarkers.register("loot_chest", LootChestMarker::apply);
        SchemMarkers.register("sentinel", SentinelMarker::apply);
    }
}
