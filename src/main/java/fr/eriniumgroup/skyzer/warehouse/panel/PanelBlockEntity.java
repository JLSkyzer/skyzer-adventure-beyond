package fr.eriniumgroup.skyzer.warehouse.panel;

import fr.eriniumgroup.skyzer.warehouse.WarehouseContent;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseNode;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** Panneau de gestion : il montre tout et ne contient rien. */
public final class PanelBlockEntity extends WarehouseNode {

    public PanelBlockEntity(BlockPos pos, BlockState state) {
        super(WarehouseContent.PANEL_BE.get(), pos, state);
    }
}
