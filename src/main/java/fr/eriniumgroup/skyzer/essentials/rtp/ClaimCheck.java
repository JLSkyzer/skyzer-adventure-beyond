package fr.eriniumgroup.skyzer.essentials.rtp;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraftforge.fml.ModList;

/** Un chunk est-il réclamé par un joueur ? Sans mod de claims : jamais. */
public interface ClaimCheck {

    ClaimCheck NONE = (d, c) -> false;

    boolean isClaimed(ResourceKey<Level> dim, ChunkPos chunk);

    static ClaimCheck current() {
        return ModList.get().isLoaded("ftbchunks") ? fr.eriniumgroup.skyzer.compat.ftbchunks.FtbClaims.INSTANCE : NONE;
    }
}
