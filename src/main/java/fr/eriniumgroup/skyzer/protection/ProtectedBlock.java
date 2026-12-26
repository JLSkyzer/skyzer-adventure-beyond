package fr.eriniumgroup.skyzer.protection;

import fr.eriniumgroup.skyzer.core.text.Texts;
import net.minecraft.network.chat.Component;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.core.permission.Perms;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import org.jetbrains.annotations.Nullable;

/**
 * Bloc du mod protégé : incassable (dureté -1, résistance énorme), jamais poussé, retiré des explosions ; seul le
 * propriétaire ou le staff le démonte (clic gauche accroupi, paquet validé par le serveur). Les faux joueurs sont
 * refusés (§9.6).
 */
public abstract class ProtectedBlock extends BaseEntityBlock {

    protected ProtectedBlock(BlockBehaviour.Properties p) {
        super(p.strength(-1.0F, 3_600_000.0F));
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public PushReaction getPistonPushReaction(BlockState state) {
        return PushReaction.BLOCK;
    }

    /** Bloc réservé au staff (Comptoir, blocs du spawn) : seul le staff pose et démonte. */
    protected boolean staffOnly() {
        return false;
    }

    /** Ce qu'on dit à qui {@link #canDismantle} vient de dire non. */
    public Component dismantleRefusal(ServerPlayer p, OwnedBlockEntity be) {
        return Texts.tr("protection.not_owner");
    }

    public boolean canDismantle(ServerPlayer p, OwnedBlockEntity be) {
        return staffOnly() ? Guard.realPlayer(p) && Perms.isStaff(p) : Ownership.canManage(p, be);
    }

    /** Objet rendu au démontage : le bloc avec ses données (propriétaire compris). */
    protected ItemStack dismantleDrop(ServerLevel l, BlockPos pos, BlockState s, OwnedBlockEntity be) {
        ItemStack stack = new ItemStack(this);
        BlockItem.setBlockEntityData(stack, be.getType(), be.saveWithoutMetadata());
        return stack;
    }

    /** Point d'extension : vider des tampons vers le joueur ou le Relais postal avant le retrait. */
    protected void onDismantle(ServerLevel l, BlockPos pos, OwnedBlockEntity be, ServerPlayer by) {}

    /** Vide ce que le bloc contient et que son objet n'emporterait pas. */
    protected List<ItemStack> takeContents(OwnedBlockEntity be) {
        return List.of();
    }

    /** Bloc que l'on ne rend jamais par courrier, même à son propriétaire. */
    protected boolean staysPut() {
        return staffOnly();
    }

    /** Retire de ce chunk les blocs de ce joueur que {@code where} désigne, contenu compris, et les rend. */
    public static List<ItemStack> collect(ServerLevel level, LevelChunk chunk, UUID owner, Predicate<BlockPos> where) {
        List<ItemStack> out = new ArrayList<>();
        for (BlockEntity be : List.copyOf(chunk.getBlockEntities().values())) {
            if (be instanceof OwnedBlockEntity o && owner.equals(o.owner()) && o.getBlockState().getBlock() instanceof ProtectedBlock b && !b.staysPut()
                    && where.test(o.getBlockPos())) {
                out.addAll(b.takeContents(o));
                out.add(b.dismantleDrop(level, o.getBlockPos(), o.getBlockState(), o));
                level.removeBlock(o.getBlockPos(), false);
            }
        }
        return out;
    }

    /** Appelé par {@link DismantlePacket} une fois toutes les vérifications faites. */
    final void dismantle(ServerLevel level, BlockPos pos, BlockState state, OwnedBlockEntity be, ServerPlayer by) {
        onDismantle(level, pos, be, by);
        ItemStack stack = dismantleDrop(level, pos, state, be);
        level.removeBlock(pos, false);
        net.minecraft.world.level.block.Block.popResource(level, pos, stack);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide && placer instanceof ServerPlayer sp && Guard.realPlayer(sp)) {
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof OwnedBlockEntity owned) {
                owned.setOwner(sp);
            }
        }
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        if (!ctx.getLevel().isClientSide) {
            if (!(ctx.getPlayer() instanceof ServerPlayer sp) || !Guard.realPlayer(sp)) {
                return null;
            }
            if (staffOnly() && !Perms.isStaff(sp)) {
                return null;
            }
        }
        return super.getStateForPlacement(ctx);
    }
}
