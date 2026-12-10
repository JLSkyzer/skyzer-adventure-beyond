package fr.eriniumgroup.skyzer.fusion.port;

import fr.eriniumgroup.skyzer.fusion.FusionCoreBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;

/** Port d'une structure de Fusion ; le noyau formé s'y rattache (non enregistré, il revalide après chargement). */
public interface FusionPort {

    void setCore(@Nullable BlockPos core);

    /** Le noyau formé qui compte ce port, sans jamais charger de chunk. */
    @Nullable
    FusionCoreBlockEntity core();

    @Nullable
    static FusionCoreBlockEntity holder(@Nullable Level level, @Nullable BlockPos core, BlockPos port) {
        return core != null && level != null && level.hasChunkAt(core)
                && level.getBlockEntity(core) instanceof FusionCoreBlockEntity c && c.uses(port) ? c : null;
    }
}
