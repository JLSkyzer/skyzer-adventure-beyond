package fr.eriniumgroup.skyzer.domain.beacon;

import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.core.permission.Perms;
import fr.eriniumgroup.skyzer.domain.Domain;
import fr.eriniumgroup.skyzer.domain.DomainResult;
import fr.eriniumgroup.skyzer.domain.DomainService;
import fr.eriniumgroup.skyzer.domain.web.DomainScreen;
import fr.eriniumgroup.skyzer.protection.OwnedBlockEntity;
import fr.eriniumgroup.skyzer.protection.ProtectedBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;
import java.util.Optional;

/** Balise de domaine : la poser lie la terre autour, la démonter la rend (E4.1). */
public final class DomainBeaconBlock extends ProtectedBlock {

    private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 16, 15);

    public static Block create() {
        return new DomainBeaconBlock(BlockBehaviour.Properties.of().noOcclusion().lightLevel(s -> 10));
    }

    private DomainBeaconBlock(BlockBehaviour.Properties p) {
        super(p);
    }

    @Override
    public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return SHAPE;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new DomainBeaconBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockState s = super.getStateForPlacement(ctx);
        if (s == null || !(ctx.getLevel() instanceof ServerLevel level) || !(ctx.getPlayer() instanceof ServerPlayer p)) {
            return s;
        }
        DomainResult no = BeaconPreview.whyNot(p, level, ctx.getClickedPos(), DomainBeaconItem.forCrew(ctx.getItemInHand()));
        if (no != null) {
            p.displayClientMessage(no.text(), true);
            p.containerMenu.sendAllDataToRemote();
            return null;
        }
        return s;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level.getBlockEntity(pos) instanceof DomainBeaconBlockEntity be) {
            be.forCrew = DomainBeaconItem.forCrew(stack);
        }
    }

    private static Optional<Domain> domain(ServerPlayer p, BlockPos pos) {
        return DomainService.get(p.server).atBeacon(p.serverLevel(), pos);
    }

    @Override
    public boolean canDismantle(ServerPlayer p, OwnedBlockEntity be) {
        Domain d = domain(p, be.getBlockPos()).orElse(null);
        if (d == null) {
            return super.canDismantle(p, be); // Balise orpheline : son poseur la reprend
        }
        return DomainService.get(p.server).whyNotRemove(p, d) == null;
    }

    @Override
    public Component dismantleRefusal(ServerPlayer p, OwnedBlockEntity be) {
        DomainResult no = domain(p, be.getBlockPos()).map(d -> DomainService.get(p.server).whyNotRemove(p, d)).orElse(null);
        return no == null ? super.dismantleRefusal(p, be) : no.text();
    }

    /** La Balise reste avec son Domaine, quel que soit celui qui l'a posée. */
    @Override
    protected boolean staysPut() {
        return true;
    }

    @Override
    protected void onDismantle(ServerLevel l, BlockPos pos, OwnedBlockEntity be, ServerPlayer by) {
        domain(by, pos).ifPresent(d -> DomainService.get(l.getServer()).remove(by, d));
    }

    @Override
    protected ItemStack dismantleDrop(ServerLevel l, BlockPos pos, BlockState s, OwnedBlockEntity be) {
        return new ItemStack(this);
    }

    /** Casse du staff en créatif : le Domaine part avec sa Balise, copie rétablissable gardée. */
    @Override
    public void playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (player instanceof ServerPlayer p && Guard.realPlayer(p) && Perms.isStaff(p)) {
            domain(p, pos).ifPresent(d -> p.sendSystemMessage(DomainService.get(p.server).staffRelease(d, p.getGameProfile().getName()).text()));
        }
        super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (player instanceof ServerPlayer p && Guard.realPlayer(p)) {
            domain(p, pos).ifPresent(d -> DomainScreen.open(p, d));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
