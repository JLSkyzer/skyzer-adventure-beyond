package fr.eriniumgroup.skyzer.warehouse.net;

import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** Bloc relié aux données qui ne range rien et qu'aucun robot ne sert : Panneau, Vigie. */
public abstract class WarehouseNode extends WarehouseBlockEntity {

    protected WarehouseNode(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public final boolean needsRail() {
        return false;
    }

    @Override
    public final long takeable(ItemKey key) {
        return 0;
    }

    @Override
    public final long room(ItemKey key, long wanted) {
        return 0;
    }

    @Override
    public final long move(ItemKey key, long delta) {
        return Math.abs(delta);
    }

    @Override
    public final long undo(ItemKey key, long delta) {
        return Math.abs(delta);
    }

    /** Un nœud ne garde que ses réglages, s'il en a. */
    @Override
    protected void saveContent(CompoundTag tag) {}

    @Override
    protected void loadContent(CompoundTag tag) {}
}
