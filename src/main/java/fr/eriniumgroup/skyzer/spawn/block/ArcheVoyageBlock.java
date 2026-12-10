package fr.eriniumgroup.skyzer.spawn.block;

import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.essentials.warp.WarpScreen;
import fr.eriniumgroup.skyzer.essentials.warp.WarpService;
import fr.eriniumgroup.skyzer.protection.ProtectedBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Arche de voyage : voile traversable. Entrer dedans ouvre l'écran des warps avec la position du cœur (le bloc {@code core=true} ;
 * les autres blocs de l'arche portent la même id, ce qui satisfait le contrôle de M3). Réservée au staff pour la pose et le démontage.
 */
public final class ArcheVoyageBlock extends ProtectedBlock {

    public static final BooleanProperty CORE = BooleanProperty.create("core");
    private static final long COOLDOWN_TICKS = 40;
    private static final int CORE_SEARCH = 6;
    private static final Map<UUID, Long> LAST_OPEN = new ConcurrentHashMap<>();

    public static Block create() {
        return new ArcheVoyageBlock(BlockBehaviour.Properties.of().noOcclusion().noCollission().lightLevel(s -> 11));
    }

    private ArcheVoyageBlock(BlockBehaviour.Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(CORE, true));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(CORE);
    }

    @Override
    protected boolean staffOnly() {
        return true;
    }

    @Override
    public boolean skipRendering(BlockState state, BlockState adjacent, Direction side) {
        return adjacent.is(this) || super.skipRendering(state, adjacent, side);
    }

    @Override
    public VoxelShape getCollisionShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return Shapes.empty();
    }

    @Override
    public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return Shapes.block();
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ArcheVoyageBlockEntity(pos, state);
    }

    @Override
    public void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (level.isClientSide || !(entity instanceof ServerPlayer p) || !Guard.realPlayer(p)) {
            return;
        }
        long now = level.getGameTime();
        Long last = LAST_OPEN.get(p.getUUID());
        if (last != null && now - last < COOLDOWN_TICKS) {
            return;
        }
        LAST_OPEN.put(p.getUUID(), now);
        ServerLevel sl = (ServerLevel) level;
        if (WarpService.get().visibleTo(p).isEmpty()) {
            p.displayClientMessage(Texts.tr("spawn.arch.no_warp"), true);
            return;
        }
        sl.sendParticles(ParticleTypes.PORTAL, p.getX(), p.getY() + 1, p.getZ(), 30, 0.4, 0.8, 0.4, 0.2);
        sl.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 1f, 1f);
        WarpScreen.open(p, coeur(level, pos));
    }

    /** Position du cœur de cette arche : le bloc {@code core=true} le plus proche (ce bloc lui-même par défaut). */
    static BlockPos coeur(Level level, BlockPos from) {
        BlockPos best = from;
        double bestD = Double.MAX_VALUE;
        for (BlockPos p : BlockPos.betweenClosed(from.offset(-CORE_SEARCH, -CORE_SEARCH, -CORE_SEARCH), from.offset(CORE_SEARCH, CORE_SEARCH, CORE_SEARCH))) {
            BlockState s = level.getBlockState(p);
            if (s.getBlock() instanceof ArcheVoyageBlock && s.getValue(CORE) && p.distSqr(from) < bestD) {
                bestD = p.distSqr(from);
                best = p.immutable();
            }
        }
        return best;
    }
}
