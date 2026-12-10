package fr.eriniumgroup.skyzer.world.fauna;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;

import java.util.EnumSet;

/**
 * Vol direct par le {@code MoveControl}, sans navigation ni recherche de chemin : vers la cible, sinon errance près du
 * sol. Ne regarde que des blocs déjà chargés.
 */
public class DirectFlightGoal extends Goal {

    private final Mob mob;
    private final double speed;
    private final int retargetTicks;
    /** Distance gardée avec la cible (0 : au contact). */
    private final double keep;
    private int cooldown;

    public DirectFlightGoal(Mob mob, double speed, int retargetTicks) {
        this(mob, speed, retargetTicks, 0);
    }

    public DirectFlightGoal(Mob mob, double speed, int retargetTicks, double keep) {
        this.mob = mob;
        this.speed = speed;
        this.retargetTicks = retargetTicks;
        this.keep = keep;
        setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        return !mob.isPassenger();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        LivingEntity target = mob.getTarget();
        if (target != null && target.isAlive()) {
            mob.getLookControl().setLookAt(target, 30f, 30f);
            double up = keep > 0 ? 3 : target.getBbHeight() * 0.4;
            if (keep > 0 && mob.distanceToSqr(target) < keep * keep && mob.getY() > target.getY() + 1) {
                return;
            }
            mob.getMoveControl().setWantedPosition(target.getX(), target.getY() + up, target.getZ(), speed);
            return;
        }
        if (--cooldown > 0) {
            return;
        }
        cooldown = retargetTicks;
        BlockPos at = mob.blockPosition().offset(mob.getRandom().nextInt(13) - 6, mob.getRandom().nextInt(5) - 2,
                mob.getRandom().nextInt(13) - 6);
        if (!mob.level().hasChunkAt(at) || !mob.level().isEmptyBlock(at)) {
            return;
        }
        // trop haut au-dessus du sol : on redescend
        int air = 0;
        BlockPos below = at.below();
        while (air < 6 && mob.level().isEmptyBlock(below)) {
            below = below.below();
            air++;
        }
        double y = air >= 6 ? mob.getY() - 2 : at.getY() + 0.3;
        mob.getMoveControl().setWantedPosition(at.getX() + 0.5, y, at.getZ() + 0.5, speed);
    }
}
