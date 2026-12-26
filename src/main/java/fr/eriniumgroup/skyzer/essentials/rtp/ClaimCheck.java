package fr.eriniumgroup.skyzer.essentials.rtp;

import fr.eriniumgroup.skyzer.domain.DomainIndex;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraftforge.fml.ModList;

/** Un chunk est-il réclamé par un joueur ? Sans mod de claims : jamais. */
public interface ClaimCheck {

    ClaimCheck NONE = (d, c) -> false;

    boolean isClaimed(ResourceKey<Level> dim, ChunkPos chunk);

    /** Domaines et claims d'un autre mod. */
    static ClaimCheck current() {
        ClaimCheck other = outside();
        return (dim, c) -> DomainIndex.at(dim, c.x, c.z) != null || other.isClaimed(dim, c);
    }

    /** Claims d'un autre mod seulement. */
    static ClaimCheck outside() {
        return ModList.get().isLoaded("ftbchunks") ? fr.eriniumgroup.skyzer.compat.ftbchunks.FtbClaims.INSTANCE : NONE;
    }
}
