package fr.eriniumgroup.skyzer.warehouse.rack;

import fr.eriniumgroup.skyzer.protection.guard.HandPicked;
import fr.eriniumgroup.skyzer.warehouse.WarehouseRight;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.warehouse.WarehouseSounds;
import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import fr.eriniumgroup.skyzer.warehouse.WarehouseAccess;
import fr.eriniumgroup.skyzer.warehouse.WarehouseService;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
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
 * Bloc de rangement posé. Clic droit sur sa façade : déposer la pile tenue ; clic gauche : prendre une pile ; Maj + clic
 * droit, main vide : réserver la case. Cassé, il garde son contenu.
 */
public abstract class ShelfBlock extends WarehouseBlock implements HandPicked {

    /** Creux des cases, côté façade : ne cache pas ce qui est devant, laisse entrer la lumière. */
    private static final Map<Direction, VoxelShape> HOLLOW = new EnumMap<>(Direction.class);

    static {
        HOLLOW.put(Direction.NORTH, Shapes.join(Shapes.block(), box(1, 1, 0, 15, 15, 3), BooleanOp.ONLY_FIRST));
        HOLLOW.put(Direction.SOUTH, Shapes.join(Shapes.block(), box(1, 1, 13, 15, 15, 16), BooleanOp.ONLY_FIRST));
        HOLLOW.put(Direction.WEST, Shapes.join(Shapes.block(), box(0, 1, 1, 3, 15, 15), BooleanOp.ONLY_FIRST));
        HOLLOW.put(Direction.EAST, Shapes.join(Shapes.block(), box(13, 1, 1, 16, 15, 15), BooleanOp.ONLY_FIRST));
    }

    protected ShelfBlock(Properties p) {
        super(p);
    }

    public abstract RackTier tier(BlockState state);

    /** Le même bloc à ce palier, tourné pareil. */
    public abstract BlockState withTier(BlockState state, RackTier to);

    /** L'objet vide de ce palier. */
    public abstract ItemStack stack(RackTier tier);

    /** Ce que contient ce palier, en une ligne. */
    public abstract Component capacity(RackTier tier);

    @Override
    public VoxelShape getOcclusionShape(BlockState state, BlockGetter level, BlockPos pos) {
        return HOLLOW.get(state.getValue(FACING));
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
        if (level.getBlockEntity(pos) instanceof ShelfBlockEntity be) {
            slot = be.whole(slot);
        }
        ItemStack held = player.getItemInHand(hand);
        boolean reserve = held.isEmpty() && player.isSecondaryUseActive() && hand == InteractionHand.MAIN_HAND;
        Component told = slot >= 0 && held.isEmpty() && !reserve && level.getBlockEntity(pos) instanceof ShelfBlockEntity be ? look(be) : null;
        if (told != null) {
            if (level.isClientSide) {
                player.displayClientMessage(told, true);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (slot < 0 || held.isEmpty() && !reserve) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (player instanceof ServerPlayer sp && level.getBlockEntity(pos) instanceof ShelfBlockEntity be) {
            if (!WarehouseAccess.check(sp, be, reserve ? WarehouseRight.MANAGE : WarehouseRight.DEPOSIT)) {
                return InteractionResult.CONSUME;
            }
            if (reserve) {
                String done = be.toggle(slot);
                if (done != null) {
                    sp.displayClientMessage(Texts.tr(done), true);
                    level.playSound(null, pos, WarehouseSounds.RACK_IN.get(), SoundSource.BLOCKS, 1F, 1.2F);
                }
            } else if (ShelfItem.hasContent(held)) {
                WarehouseAccess.refuse(sp, "warehouse.rack.nested");
            } else {
                ItemKey key = ItemKey.of(held);
                long n = WarehouseService.get(sp.server).handInsert(be, slot, key, held.getCount());
                if (n > 0) {
                    WarehouseService.get(sp.server).byHand(be, sp.getGameProfile().getName(), key, n);
                    if (!sp.getAbilities().instabuild) {
                        held.shrink((int) n);
                    }
                    level.playSound(null, pos, WarehouseSounds.RACK_IN.get(), SoundSource.BLOCKS, 1F, 1F);
                } else {
                    sp.displayClientMessage(Texts.tr(refusal(be, slot, key)), true);
                }
            }
        }
        return InteractionResult.CONSUME;
    }

    /** Ce que dit un clic à main vide ; {@code null} : rien. */
    @Nullable
    protected Component look(ShelfBlockEntity be) {
        return null;
    }

    /** Pourquoi cette case n'a rien pris. */
    protected String refusal(ShelfBlockEntity be, int slot, ItemKey key) {
        return be.shownKey(slot) == null || be.shownKey(slot).equals(key) ? "warehouse.rack.full" : "warehouse.rack.other";
    }

    /** Case remplie que le joueur vise, ou -1 : le bloc se casse alors comme un autre. */
    public static int aimedSlot(Player p, BlockPos pos) {
        HitResult h = p.pick(p.getBlockReach() + 1, 1F, false);
        if (!(h instanceof BlockHitResult b) || !b.getBlockPos().equals(pos) || !(p.level().getBlockEntity(pos) instanceof ShelfBlockEntity be)) {
            return -1;
        }
        int slot = be.whole(slotAt(be.getBlockState(), pos, b.getDirection(), b.getLocation()));
        return slot >= 0 && be.canTake(slot) ? slot : -1;
    }

    /** Accroupi, on casse. */
    @Override
    public boolean picks(Player p, BlockPos pos) {
        return !p.isShiftKeyDown() && !p.isSpectator() && aimedSlot(p, pos) >= 0;
    }

    /** Clic gauche sur une case remplie : prend une pile. */
    public static void takeByHand(ServerPlayer p, BlockPos pos, int slot) {
        if (!(p.level().getBlockEntity(pos) instanceof ShelfBlockEntity be)) {
            return;
        }
        if (!WarehouseAccess.check(p, be, WarehouseRight.TAKE)) {
            return;
        }
        ItemKey key = be.handKey(slot);
        long n = key == null ? 0 : WarehouseService.get(p.server).handExtract(be, slot, key.maxStack());
        if (n > 0) {
            WarehouseService.get(p.server).byHand(be, p.getGameProfile().getName(), key, -n);
            ItemHandlerHelper.giveItemToPlayer(p, key.stack(n));
            p.level().playSound(null, pos, WarehouseSounds.RACK_OUT.get(), SoundSource.BLOCKS, 1F, 1F);
        } else {
            WarehouseAccess.refuse(p, "warehouse.rack.reserved");
        }
    }

    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return List.of(params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof ShelfBlockEntity be ? be.asItem() : stack(tier(state)));
    }

    @Override
    public ItemStack getCloneItemStack(BlockGetter level, BlockPos pos, BlockState state) {
        return stack(tier(state));
    }

    /** En créatif, un rack plein cassé tombe quand même : son contenu ne disparaît pas. */
    @Override
    public void playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && player.isCreative() && level.getBlockEntity(pos) instanceof ShelfBlockEntity be && !be.shelf().isEmpty()) {
            ItemEntity e = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, be.asItem());
            e.setDefaultPickUpDelay();
            level.addFreshEntity(e);
        }
        super.playerWillDestroy(level, pos, state, player);
    }

    /** Remplace le bloc par son palier supérieur, contenu compris. */
    public static void upgrade(Level level, BlockPos pos, BlockState old, RackTier to) {
        level.setBlock(pos, ((ShelfBlock) old.getBlock()).withTier(old, to), Block.UPDATE_ALL);
        if (level.getBlockEntity(pos) instanceof ShelfBlockEntity be) {
            be.refreshTier();
        }
    }
}
