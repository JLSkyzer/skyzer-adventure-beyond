package fr.eriniumgroup.skyzer.world.sentinel;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;

/** Sentinelle à Sève : garde 8 à 14 blocs, charge 30 ticks puis tire un rayon, recharge 80 ticks. */
public final class SentinelSapcaster extends SentinelBase {

    private static final int CHARGE = 30, RECHARGE = 80;
    private int charge;

    public SentinelSapcaster(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder attributes() {
        return createAttributes().add(Attributes.MAX_HEALTH, 28).add(Attributes.ARMOR, 4)
                .add(Attributes.ATTACK_DAMAGE, 6).add(Attributes.MOVEMENT_SPEED, 0.22).add(Attributes.FOLLOW_RANGE, 32);
    }

    @Override
    protected void combat(LivingEntity target) {
        getLookControl().setLookAt(target, 30f, 30f);
        if (charge > 0) {
            if (--charge == 0) {
                attackCooldown = RECHARGE;
                triggerAnim("corps", "fire");
                SapBeam.fire(this, target);
            }
            return;
        }
        double distance = distanceTo(target);
        boolean sight = hasLineOfSight(target);
        if (attackCooldown == 0 && sight && distance <= SapBeam.LENGTH - 1) {
            getNavigation().stop();
            charge = CHARGE;
            triggerAnim("corps", "charge");
        } else if (distance < 8) {
            Vec3 away = DefaultRandomPos.getPosAway(this, 12, 4, target.position());
            if (away != null) {
                moveTowards(away.x, away.y, away.z);
            }
        } else if (distance > 14 || !sight) {
            moveTowards(target);
        } else {
            getNavigation().stop();
        }
    }

    @Override
    protected void idle() {
        charge = 0;
        super.idle();
    }

    @Override
    protected void registerAnimations(AnimatableManager.ControllerRegistrar controllers) {
        AnimationController<SentinelBase> c = bodyController();
        c.triggerableAnim("charge", RawAnimation.begin().thenPlay("charge"));
        c.triggerableAnim("fire", RawAnimation.begin().thenPlay("fire"));
        controllers.add(c);
    }
}
