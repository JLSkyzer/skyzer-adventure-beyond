package fr.eriniumgroup.skyzer.warehouse.rack;

import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.warehouse.WarehouseContent;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Rack : 4 cases visibles sur sa façade. Chaque palier est un bloc. */
public final class RackBlock extends ShelfBlock {

    private final RackTier tier;

    public RackBlock(RackTier tier, Properties p) {
        super(p);
        this.tier = tier;
    }

    @Override
    public RackTier tier(BlockState state) {
        return tier;
    }

    @Override
    public BlockState withTier(BlockState state, RackTier to) {
        return WarehouseContent.rack(to).defaultBlockState().setValue(FACING, state.getValue(FACING));
    }

    @Override
    public ItemStack stack(RackTier t) {
        return new ItemStack(WarehouseContent.rack(t));
    }

    @Override
    public Component capacity(RackTier t) {
        return Texts.tr("warehouse.rack.capacity", t.stacks());
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new RackBlockEntity(pos, state);
    }

    /** Un rack amélioré sur place garde son entité, donc son contenu. */
    @Override
    protected boolean keepsEntity(BlockState old, BlockState now) {
        return now.getBlock() instanceof RackBlock;
    }
}
