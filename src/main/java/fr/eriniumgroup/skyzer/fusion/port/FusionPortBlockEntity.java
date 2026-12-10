package fr.eriniumgroup.skyzer.fusion.port;

import fr.eriniumgroup.skyzer.fusion.FusionCoreBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;

/** Port d'une structure de Fusion ; le noyau formé s'y rattache (non enregistré, il revalide après chargement). */
public abstract class FusionPortBlockEntity extends BlockEntity {

    @Nullable
    private BlockPos core;

    protected FusionPortBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public void setCore(@Nullable BlockPos core) {
        this.core = core;
    }

    /** Le noyau formé qui compte ce port, sans jamais charger de chunk. */
    @Nullable
    public FusionCoreBlockEntity core() {
        return core != null && level != null && level.hasChunkAt(core)
                && level.getBlockEntity(core) instanceof FusionCoreBlockEntity c && c.uses(worldPosition) ? c : null;
    }
}
