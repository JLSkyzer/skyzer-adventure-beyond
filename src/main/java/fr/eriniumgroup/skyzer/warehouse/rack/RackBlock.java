package fr.eriniumgroup.skyzer.warehouse.rack;

import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import fr.eriniumgroup.skyzer.warehouse.WarehouseAccess;
import fr.eriniumgroup.skyzer.warehouse.WarehouseContent;
import fr.eriniumgroup.skyzer.warehouse.WarehouseService;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.items.ItemHandlerHelper;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Rack : 4 cases visibles sur sa façade. Clic droit sur une case : déposer la pile tenue ; clic gauche : prendre une
 * pile. Cassé, il garde son contenu.
 */
public final class RackBlock extends WarehouseBlock {

    /** Creux des cases, côté façade : ne cache pas ce qui est devant, laisse entrer la lumière. */
    private static final Map<Direction, VoxelShape> HOLLOW = new EnumMap<>(Direction.class);

    static {
        HOLLOW.put(Direction.NORTH, Shapes.join(Shapes.block(), box(1, 1, 0, 15, 15, 3), BooleanOp.ONLY_FIRST));
        HOLLOW.put(Direction.SOUTH, Shapes.join(Shapes.block(), box(1, 1, 13, 15, 15, 16), BooleanOp.ONLY_FIRST));
        HOLLOW.put(Direction.WEST, Shapes.join(Shapes.block(), box(0, 1, 1, 3, 15, 15), BooleanOp.ONLY_FIRST));
        HOLLOW.put(Direction.EAST, Shapes.join(Shapes.block(), box(13, 1, 1, 16, 15, 15), BooleanOp.ONLY_FIRST));
    }

    private final RackTier tier;

    public RackBlock(RackTier tier, Properties p) {
        super(p);
        this.tier = tier;
    }

    public RackTier tier() {
        return tier;
    }

    @Override
    public VoxelShape getOcclusionShape(BlockState state, BlockGetter level, BlockPos pos) {
        return HOLLOW.get(state.getValue(FACING));
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new RackBlockEntity(pos, state);
    }

    /** Un rack amélioré sur place garde son entité, donc son contenu. */
    @Override
    protected boolean keepsEntity(BlockState old, BlockState now) {
        return now.getBlock() instanceof RackBlock;
    }

    /**
     * Case visée sur la façade : 0 et 1 en haut, 2 et 3 en bas, de gauche à droite pour qui regarde ; -1 ailleurs.
     */
    public static int slotAt(BlockState state, BlockPos pos, Direction face, Vec3 hit) {
        Direction front = state.getValue(FACING);
        if (face != front) {
            return -1;
        }
        double x = hit.x - pos.getX(), y = hit.y - pos.getY(), z = hit.z - pos.getZ();
        double right = switch (front) {
            case NORTH -> 1 - x;
            case SOUTH -> x;
            case WEST -> z;
            default -> 1 - z;
        };
        return (y >= 0.5 ? 0 : 2) + (right >= 0.5 ? 1 : 0);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        int slot = slotAt(state, pos, hit.getDirection(), hit.getLocation());
        ItemStack held = player.getItemInHand(hand);
        if (slot < 0 || held.isEmpty()) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (player instanceof ServerPlayer sp && level.getBlockEntity(pos) instanceof RackBlockEntity be) {
            if (!WarehouseAccess.may(sp, be)) {
                sp.displayClientMessage(Texts.tr("warehouse.denied"), true);
            } else if (RackItem.hasContent(held)) {
                sp.displayClientMessage(Texts.tr("warehouse.rack.nested"), true);
            } else {
                ItemKey key = ItemKey.of(held);
                long n = WarehouseService.get(sp.server).handInsert(be, slot, key, held.getCount());
                if (n > 0) {
                    if (!sp.getAbilities().instabuild) {
                        held.shrink((int) n);
                    }
                    level.playSound(null, pos, SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 0.7F, 1.1F);
                } else {
                    sp.displayClientMessage(Texts.tr(be.storage().key(slot) == null || be.storage().key(slot).equals(key)
                            ? "warehouse.rack.full" : "warehouse.rack.other"), true);
                }
            }
        }
        return InteractionResult.CONSUME;
    }

    /** Case remplie que le joueur vise, ou -1 : le bloc se casse alors comme un autre. */
    public static int aimedSlot(Player p, BlockPos pos) {
        HitResult h = p.pick(p.getBlockReach() + 1, 1F, false);
        if (!(h instanceof BlockHitResult b) || !b.getBlockPos().equals(pos) || !(p.level().getBlockEntity(pos) instanceof RackBlockEntity be)) {
            return -1;
        }
        int slot = slotAt(be.getBlockState(), pos, b.getDirection(), b.getLocation());
        return slot >= 0 && be.storage().key(slot) != null ? slot : -1;
    }

    /** Clic gauche sur une case remplie : prend une pile. */
    public static void takeByHand(ServerPlayer p, BlockPos pos, int slot) {
        if (!(p.level().getBlockEntity(pos) instanceof RackBlockEntity be)) {
            return;
        }
        if (!WarehouseAccess.may(p, be)) {
            p.displayClientMessage(Texts.tr("warehouse.denied"), true);
            return;
        }
        ItemKey key = be.storage().key(slot);
        long n = WarehouseService.get(p.server).handExtract(be, slot, key.maxStack());
        if (n > 0) {
            ItemHandlerHelper.giveItemToPlayer(p, key.stack(n));
            p.level().playSound(null, pos, SoundEvents.ITEM_FRAME_REMOVE_ITEM, SoundSource.BLOCKS, 0.7F, 1.1F);
        } else {
            p.displayClientMessage(Texts.tr("warehouse.rack.reserved"), true);
        }
    }

    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return List.of(params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof RackBlockEntity be ? be.asItem(this) : new ItemStack(this));
    }

    @Override
    public ItemStack getCloneItemStack(BlockGetter level, BlockPos pos, BlockState state) {
        return new ItemStack(this);
    }

    /** En créatif, un rack plein cassé tombe quand même : son contenu ne disparaît pas. */
    @Override
    public void playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && player.isCreative() && level.getBlockEntity(pos) instanceof RackBlockEntity be && !be.storage().isEmpty()) {
            ItemEntity e = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, be.asItem(this));
            e.setDefaultPickUpDelay();
            level.addFreshEntity(e);
        }
        super.playerWillDestroy(level, pos, state, player);
    }

    /** Remplace le bloc par son palier supérieur, contenu compris. */
    public static void upgrade(Level level, BlockPos pos, BlockState old, RackTier to) {
        level.setBlock(pos, WarehouseContent.rack(to).defaultBlockState().setValue(FACING, old.getValue(FACING)), Block.UPDATE_ALL);
        if (level.getBlockEntity(pos) instanceof RackBlockEntity be) {
            be.refreshTier();
        }
    }
}
