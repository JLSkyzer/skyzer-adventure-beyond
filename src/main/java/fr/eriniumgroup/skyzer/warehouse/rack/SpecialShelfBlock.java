package fr.eriniumgroup.skyzer.warehouse.rack;

import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/** Casier ou Rack compacteur : un seul bloc, dont le palier est un état. Les kits des racks y vont aussi. */
public final class SpecialShelfBlock extends ShelfBlock {

    public enum Kind { LOCKER, COMPACTOR }

    public static final EnumProperty<RackTier> TIER = EnumProperty.create("tier", RackTier.class);

    private final Kind kind;

    public SpecialShelfBlock(Kind kind, Properties p) {
        super(p);
        this.kind = kind;
        registerDefaultState(defaultBlockState().setValue(TIER, RackTier.BASE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        super.createBlockStateDefinition(b);
        b.add(TIER);
    }

    @Override
    public RackTier tier(BlockState state) {
        return state.getValue(TIER);
    }

    @Override
    public BlockState withTier(BlockState state, RackTier to) {
        return state.setValue(TIER, to);
    }

    @Override
    public ItemStack stack(RackTier tier) {
        ItemStack s = new ItemStack(this);
        if (tier != RackTier.BASE) {
            s.getOrCreateTagElement("BlockStateTag").putString(TIER.getName(), tier.getSerializedName());
        }
        return s;
    }

    @Override
    public Component capacity(RackTier tier) {
        return kind == Kind.LOCKER ? Texts.tr("warehouse.locker.capacity", LockerBlockEntity.cases(tier))
                : Texts.tr("warehouse.compactor.capacity", CompactorBlockEntity.stacks(tier));
    }

    @Override
    protected Component look(ShelfBlockEntity be) {
        return kind == Kind.LOCKER ? Texts.tr("warehouse.locker.used", be.usedCases(), be.cases()) : null;
    }

    @Override
    protected String refusal(ShelfBlockEntity be, int slot, ItemKey key) {
        if (kind == Kind.LOCKER) {
            return key.maxStack() == 1 ? "warehouse.rack.full" : "warehouse.locker.stacks";
        }
        return be.shelf().holds(key) ? "warehouse.rack.full" : be.usedCases() == 0 ? "warehouse.compactor.no" : "warehouse.rack.other";
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return kind == Kind.LOCKER ? new LockerBlockEntity(pos, state) : new CompactorBlockEntity(pos, state);
    }
}
