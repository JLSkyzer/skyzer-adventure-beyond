package fr.eriniumgroup.skyzer.compat.ftbchunks;

import dev.architectury.event.CompoundEventResult;
import dev.ftb.mods.ftbchunks.api.ClaimResult;
import dev.ftb.mods.ftbchunks.api.event.ClaimedChunkEvent;
import fr.eriniumgroup.skyzer.space.city.layout.CityLayout;
import fr.eriniumgroup.skyzer.space.system.SkyzerDimensions;

/** Les ponts de la Cité ne se revendiquent pas (les quartiers le sont déjà par leurs zones {@code NO_CLAIM}). */
public final class CityClaimGuard {

    private CityClaimGuard() {}

    public static void register() {
        ClaimedChunkEvent.BEFORE_CLAIM.register((source, chunk) -> {
            var pos = chunk.getPos();
            return pos.dimension() == SkyzerDimensions.FROZEN_CITY && CityLayout.chunkHasBridge(pos.x(), pos.z())
                    ? CompoundEventResult.interruptFalse(ClaimResult.customProblem("skyzer_beyond.zone.denied.claim"))
                    : CompoundEventResult.pass();
        });
    }
}
