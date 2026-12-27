package fr.eriniumgroup.skyzer.warehouse.panel;

import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import fr.eriniumgroup.skyzer.warehouse.WarehouseContent;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;

/** Panneau de gestion : il montre tout et ne contient rien. */
public final class PanelBlockEntity extends WarehouseBlockEntity {

    public PanelBlockEntity(BlockPos pos, BlockState state) {
        super(WarehouseContent.PANEL_BE.get(), pos, state);
    }

    @Override
    public boolean needsRail() {
        return false;
    }

    @Override
    public long takeable(ItemKey key) {
        return 0;
    }

    @Override
    public long room(ItemKey key, long wanted) {
        return 0;
    }

    @Override
    public long move(ItemKey key, long delta) {
        return Math.abs(delta);
    }

    @Override
    public long undo(ItemKey key, long delta) {
        return Math.abs(delta);
    }

    @Override
    protected void saveContent(CompoundTag tag) {}

    @Override
    protected void loadContent(CompoundTag tag) {}
}
