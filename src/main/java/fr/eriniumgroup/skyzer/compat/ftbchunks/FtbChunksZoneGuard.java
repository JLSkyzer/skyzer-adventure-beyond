package fr.eriniumgroup.skyzer.compat.ftbchunks;

import dev.architectury.event.CompoundEventResult;
import dev.ftb.mods.ftbchunks.api.ClaimResult;
import dev.ftb.mods.ftbchunks.api.event.ClaimedChunkEvent;
import fr.eriniumgroup.skyzer.protection.zone.ZoneFlag;
import fr.eriniumgroup.skyzer.protection.zone.ZoneService;

/** Refuse tout claim FTB Chunks d'un chunk qui recoupe une zone {@code NO_CLAIM} (mod optionnel : classe chargée seulement s'il est présent). */
public final class FtbChunksZoneGuard {

    private FtbChunksZoneGuard() {}

    public static void register() {
        ClaimedChunkEvent.BEFORE_CLAIM.register((source, chunk) -> {
            var pos = chunk.getPos();
            int minX = pos.x() << 4, minZ = pos.z() << 4;
            for (var zone : ZoneService.get(source.getServer()).all()) {
                if (zone.dim().equals(pos.dimension()) && zone.has(ZoneFlag.NO_CLAIM)
                        && zone.box().intersects(minX, minZ, minX + 15, minZ + 15)) {
                    return CompoundEventResult.interruptFalse(ClaimResult.customProblem("skyzer_beyond.zone.denied.claim"));
                }
            }
            return CompoundEventResult.pass();
        });
    }
}
