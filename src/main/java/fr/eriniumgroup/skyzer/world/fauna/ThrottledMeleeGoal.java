package fr.eriniumgroup.skyzer.world.fauna;

import fr.eriniumgroup.skyzer.world.entity.ai.TickThrottle;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import software.bernie.geckolib.animatable.GeoEntity;

import java.util.EnumSet;

/** Corps à corps dont le chemin n'est recalculé qu'une fois tous les {@code repathTicks}. */
public class ThrottledMeleeGoal extends Goal {

    private final PathfinderMob mob;
    private final double speed;
    private final TickThrottle repath;
    private int cooldown;
    private int paths;

    public ThrottledMeleeGoal(PathfinderMob mob, double speed) {
        this(mob, speed, 20);
    }

    public ThrottledMeleeGoal(PathfinderMob mob, double speed, int repathTicks) {
        this.mob = mob;
        this.speed = speed;
        this.repath = new TickThrottle(repathTicks);
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    /** Nombre de recherches de chemin lancées (essais). */
    public int paths() {
        return paths;
    }

    /** La cible est-elle à portée de coup (boîtes qui se touchent presque) et visible ? */
    public static boolean inReach(PathfinderMob mob, LivingEntity target) {
        return mob.getBoundingBox().inflate(0.8, 0.5, 0.8).intersects(target.getBoundingBox())
                && mob.getSensing().hasLineOfSight(target);
    }

    @Override
    public boolean canUse() {
        LivingEntity target = mob.getTarget();
        return target != null && target.isAlive();
    }

    @Override
    public void start() {
        repath.reset();
    }

    @Override
    public void stop() {
        mob.getNavigation().stop();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        LivingEntity target = mob.getTarget();
        if (target == null) {
            return;
        }
        mob.getLookControl().setLookAt(target, 30f, 30f);
        if (cooldown > 0) {
            cooldown--;
        }
        if (repath.ready(mob.level().getGameTime())) {
            paths++;
            mob.getNavigation().moveTo(target, speed);
        }
        if (cooldown == 0 && inReach(mob, target)) {
            cooldown = 20;
            mob.swing(InteractionHand.MAIN_HAND);
            if (mob instanceof GeoEntity geo) {
                geo.triggerAnim(FaunaAnimations.ACTION, "attack");
            }
            mob.doHurtTarget(target);
        }
    }
}
