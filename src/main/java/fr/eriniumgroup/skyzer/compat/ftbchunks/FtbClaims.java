package fr.eriniumgroup.skyzer.compat.ftbchunks;

import dev.ftb.mods.ftbchunks.api.FTBChunksAPI;
import dev.ftb.mods.ftblibrary.math.ChunkDimPos;
import fr.eriniumgroup.skyzer.essentials.rtp.ClaimCheck;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;

/** Claims FTB Chunks (mod optionnel : cette classe n'est chargée que s'il est présent). */
public final class FtbClaims implements ClaimCheck {

    public static final FtbClaims INSTANCE = new FtbClaims();

    private FtbClaims() {}

    @Override
    public boolean isClaimed(ResourceKey<Level> dim, ChunkPos chunk) {
        FTBChunksAPI.API api = FTBChunksAPI.api();
        return api.isManagerLoaded() && api.getManager().getChunk(new ChunkDimPos(dim, chunk)) != null;
    }
}
