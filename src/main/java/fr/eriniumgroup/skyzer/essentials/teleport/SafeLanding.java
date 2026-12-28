package fr.eriniumgroup.skyzer.essentials.teleport;

import fr.eriniumgroup.skyzer.essentials.rtp.RtpService;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;

/** Arrivée d'une téléportation : l'endroit exact s'il ne tue pas, sinon le plus proche où l'on tient debout. */
public final class SafeLanding {

    /** Chute sans dégât. */
    private static final int SOFT_FALL = 3;
    private static final int DEEP = 64;
    private static final int RADIUS = 8;

    private SafeLanding() {}

    public static Optional<Vec3> find(ServerLevel level, Vec3 at, boolean canFly) {
        if (!deadly(level, at, canFly)) {
            return Optional.of(at);
        }
        BlockPos feet = BlockPos.containing(at);
        int ground = groundBelow(level, feet, DEEP);
        if (ground > 0 && stands(level, feet.below(ground - 1))) {
            return Optional.of(center(feet.below(ground - 1)));
        }
        BlockPos best = null;
        double nearest = Double.MAX_VALUE;
        for (BlockPos p : BlockPos.betweenClosed(feet.offset(-RADIUS, -RADIUS, -RADIUS), feet.offset(RADIUS, RADIUS, RADIUS))) {
            double d = p.distSqr(feet);
            if (d < nearest && stands(level, p)) {
                nearest = d;
                best = p.immutable();
            }
        }
        return Optional.ofNullable(best).map(SafeLanding::center);
    }

    private static Vec3 center(BlockPos p) {
        return Vec3.atBottomCenterOf(p);
    }

    /** Lave, feu, mur, vide ou longue chute. Un plafond bas ne compte pas : le joueur se baisse tout seul. */
    public static boolean deadly(ServerLevel level, Vec3 at, boolean canFly) {
        BlockPos feet = BlockPos.containing(at);
        if (feet.getY() < level.getMinBuildHeight() || burns(level, feet) || burns(level, feet.above())) {
            return true;
        }
        if (!level.noCollision(new AABB(at.x - 0.29, at.y + 0.01, at.z - 0.29, at.x + 0.29, at.y + 0.6, at.z + 0.29))) {
            return true;
        }
        return !canFly && groundBelow(level, feet, SOFT_FALL + 1) <= 0;
    }

    /** Distance du premier appui sous les pieds (1 : juste dessous), 0 s'il n'y en a pas, si loin ou si c'est de la lave. */
    private static int groundBelow(ServerLevel level, BlockPos feet, int depth) {
        if (!level.getBlockState(feet).getCollisionShape(level, feet).isEmpty() || holds(level, feet)) {
            return 1;
        }
        for (int i = 1; i <= depth; i++) {
            BlockPos p = feet.below(i);
            if (p.getY() < level.getMinBuildHeight() || burns(level, p)) {
                return 0;
            }
            if (!level.getBlockState(p).getCollisionShape(level, p).isEmpty() || holds(level, p)) {
                return i;
            }
        }
        return 0;
    }

    /** Eau, échelle, liane : on ne tombe pas. */
    private static boolean holds(ServerLevel level, BlockPos p) {
        return level.getFluidState(p).is(FluidTags.WATER) || level.getBlockState(p).is(BlockTags.CLIMBABLE);
    }

    private static boolean burns(ServerLevel level, BlockPos p) {
        BlockState s = level.getBlockState(p);
        return level.getFluidState(p).is(FluidTags.LAVA) || s.is(BlockTags.FIRE) || CampfireBlock.isLitCampfire(s);
    }

    private static boolean stands(ServerLevel level, BlockPos feet) {
        return feet.getY() > level.getMinBuildHeight() && RtpService.isSafe(level, feet) && !burns(level, feet) && !burns(level, feet.above())
                && !burns(level, feet.below()) && !level.getBlockState(feet.below()).is(Blocks.MAGMA_BLOCK);
    }
}
