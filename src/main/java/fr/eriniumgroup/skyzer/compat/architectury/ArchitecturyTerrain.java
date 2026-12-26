package fr.eriniumgroup.skyzer.compat.architectury;

import dev.architectury.event.EventResult;
import dev.architectury.event.events.common.BlockEvent;
import fr.eriniumgroup.skyzer.domain.DomainAction;
import fr.eriniumgroup.skyzer.protection.guard.TerrainGuard;

/** Les marteaux de Just Hammers cassent en zone et ne préviennent que par Architectury. */
public final class ArchitecturyTerrain {

    private ArchitecturyTerrain() {}

    public static void init() {
        BlockEvent.BREAK.register((level, pos, state, player, xp) ->
                TerrainGuard.free(level, pos) || TerrainGuard.check(level, pos, player, DomainAction.BUILD) ? EventResult.pass() : EventResult.interruptFalse());
    }
}
