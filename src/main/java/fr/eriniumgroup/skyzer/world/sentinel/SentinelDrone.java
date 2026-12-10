package fr.eriniumgroup.skyzer.world.sentinel;

import net.minecraft.core.BlockPos;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;

/** Drone sentinelle : vole en essaim, plonge sur sa cible puis reprend de la hauteur. Rentre au nid par les airs. */
public final class SentinelDrone extends SentinelBase {

    private static final RawAnimation FLY = RawAnimation.begin().thenLoop("fly");

    public SentinelDrone(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        moveControl = new FlyingMoveControl(this, 20, true);
        setNoGravity(true);
    }

    public static AttributeSupplier.Builder attributes() {
        return createAttributes().add(Attributes.MAX_HEALTH, 6).add(Attributes.ATTACK_DAMAGE, 2)
                .add(Attributes.MOVEMENT_SPEED, 0.25).add(Attributes.FLYING_SPEED, 0.45).add(Attributes.FOLLOW_RANGE, 32);
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        FlyingPathNavigation navigation = new FlyingPathNavigation(this, level);
        navigation.setCanOpenDoors(false);
        navigation.setCanFloat(true);
        return navigation;
    }

    /** Vise directement la cible : aucune recherche de chemin en combat. */
    @Override
    protected void combat(LivingEntity target) {
        getLookControl().setLookAt(target, 30f, 30f);
        if (attackCooldown == 0) {
            getNavigation().stop();
            getMoveControl().setWantedPosition(target.getX(), target.getEyeY() - 0.3, target.getZ(), 1.2);
            if (getBoundingBox().inflate(0.4).intersects(target.getBoundingBox())) {
                attackCooldown = 30;
                triggerAnim("corps", "dive");
                doHurtTarget(target);
            }
        } else {
            getMoveControl().setWantedPosition(target.getX(), target.getY() + 3.5, target.getZ(), 1.0);
        }
    }

    @Override
    protected void checkFallDamage(double y, boolean onGround, BlockState state, BlockPos pos) {}

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    protected void registerAnimations(AnimatableManager.ControllerRegistrar controllers) {
        AnimationController<SentinelDrone> c = new AnimationController<>(this, "corps", 3,
                state -> state.setAndContinue(isNoAi() ? DORMANT : FLY));
        c.triggerableAnim("dive", RawAnimation.begin().thenPlay("dive"));
        c.triggerableAnim("wake", RawAnimation.begin().thenPlay("wake"));
        controllers.add(c);
    }
}
