package fr.eriniumgroup.skyzer.warehouse.rack;

import fr.eriniumgroup.skyzer.warehouse.WarehouseRight;
import fr.eriniumgroup.skyzer.warehouse.WarehouseAccess;
import fr.eriniumgroup.skyzer.warehouse.WarehouseService;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fluids.FluidUtil;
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

/** Casier, Rack compacteur ou Cuve : un seul bloc, dont le palier est un état. Les kits des racks y vont aussi. */
public final class SpecialShelfBlock extends ShelfBlock {

    public enum Kind { LOCKER, COMPACTOR, TANK }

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
        return switch (kind) {
            case LOCKER -> Texts.tr("warehouse.locker.capacity", LockerBlockEntity.cases(tier));
            case COMPACTOR -> Texts.tr("warehouse.compactor.capacity", CompactorBlockEntity.stacks(tier));
            case TANK -> Texts.tr("warehouse.tank.capacity", DropItem.buckets(4 * TankBlockEntity.capacity(tier)));
        };
    }

    @Override
    protected Component look(ShelfBlockEntity be) {
        return kind == Kind.LOCKER ? Texts.tr("warehouse.locker.used", be.usedCases(), be.cases()) : null;
    }

    @Override
    protected String refusal(ShelfBlockEntity be, int slot, ItemKey key) {
        if (kind == Kind.TANK) {
            return "warehouse.tank.items";
        }
        if (kind == Kind.LOCKER) {
            return key.maxStack() == 1 ? "warehouse.rack.full" : "warehouse.locker.stacks";
        }
        return be.shelf().holds(key) ? "warehouse.rack.full" : be.usedCases() == 0 ? "warehouse.compactor.no" : "warehouse.rack.other";
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return switch (kind) {
            case LOCKER -> new LockerBlockEntity(pos, state);
            case COMPACTOR -> new CompactorBlockEntity(pos, state);
            case TANK -> new TankBlockEntity(pos, state);
        };
    }

    /** Cuve : un seau, ou tout récipient à fluide, se vide ou se remplit dans la case visée. */
    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        int slot = kind == Kind.TANK ? slotAt(state, pos, hit.getDirection(), hit.getLocation()) : -1;
        if (slot < 0 || !player.getItemInHand(hand).copyWithCount(1).getCapability(ForgeCapabilities.FLUID_HANDLER_ITEM).isPresent()) {
            return super.use(state, level, pos, player, hand, hit);
        }
        if (player instanceof ServerPlayer sp && level.getBlockEntity(pos) instanceof TankBlockEntity be) {
            ItemKey was = be.shownKey(slot);
            long had = be.shownCount(slot);
            boolean deposit = WarehouseAccess.may(sp, be, WarehouseRight.DEPOSIT), take = WarehouseAccess.may(sp, be, WarehouseRight.TAKE);
            if (FluidUtil.interactWithFluidHandler(sp, hand, be.hand(slot, deposit, take))) {
                WarehouseService.get(sp.server).byHand(be, sp.getGameProfile().getName(), was == null ? be.shownKey(slot) : was, be.shownCount(slot) - had);
            } else if (!deposit || !take) {
                WarehouseAccess.refuse(sp, deposit ? WarehouseRight.TAKE : WarehouseRight.DEPOSIT);
            } else {
                sp.displayClientMessage(Texts.tr(be.shownKey(slot) == null ? "warehouse.tank.none" : "warehouse.tank.no"), true);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
