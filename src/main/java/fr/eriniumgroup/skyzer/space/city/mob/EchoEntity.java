package fr.eriniumgroup.skyzer.space.city.mob;

import fr.eriniumgroup.skyzer.world.entity.SkyzerGeoEntity;
import fr.eriniumgroup.skyzer.world.entity.ai.TickThrottle;
import fr.eriniumgroup.skyzer.world.fauna.ThrottledMeleeGoal;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;

/** Écho : ombre des tempêtes, traverse la glace par petits bonds. Jamais sauvegardé, dissipé après la tempête. */
public class EchoEntity extends SkyzerGeoEntity implements Enemy {

    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("walk");

    private final TickThrottle blink = new TickThrottle(60);
    private int fade = -1;

    public EchoEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder attributes() {
        return createAttributes().add(Attributes.MAX_HEALTH, 24).add(Attributes.ATTACK_DAMAGE, 6)
                .add(Attributes.MOVEMENT_SPEED, 0.27).add(Attributes.FOLLOW_RANGE, 32);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(2, new ThrottledMeleeGoal(this, 1.0));
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 12f));
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, 20, false, false, null));
    }

    /** La tempête finit : l'Écho s'efface en dix secondes. */
    public void dissipate() {
        if (fade < 0) {
            fade = 200;
        }
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel level)) {
            return;
        }
        if (fade >= 0 && fade-- == 0) {
            level.sendParticles(ParticleTypes.REVERSE_PORTAL, getX(), getY() + 1, getZ(), 24, 0.3, 0.8, 0.3, 0.02);
            discard();
            return;
        }
        LivingEntity target = getTarget();
        if (target != null && distanceToSqr(target) > 9 && blink.ready(level.getGameTime())) {
            blinkTowards(level, target);
        }
    }

    /** Bond de 8 blocs au plus vers la cible, à travers murs et glace, sur un sol plein. */
    private void blinkTowards(ServerLevel level, LivingEntity target) {
        Vec3 step = target.position().subtract(position());
        Vec3 to = position().add(step.normalize().scale(Math.min(8, step.length() - 1.5)));
        BlockPos pos = BlockPos.containing(to);
        for (int dy = 2; dy >= -3; dy--) {
            BlockPos p = pos.above(dy);
            if (level.hasChunkAt(p) && level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP)
                    && level.noCollision(this, getBoundingBox().move(p.getX() + 0.5 - getX(), p.getY() - getY(),
                    p.getZ() + 0.5 - getZ()))) {
                level.sendParticles(ParticleTypes.REVERSE_PORTAL, getX(), getY() + 1, getZ(), 16, 0.3, 0.7, 0.3, 0.02);
                teleportTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5);
                playSound(SoundEvents.AMETHYST_BLOCK_RESONATE, 1f, 0.6f);
                triggerAnim("corps", "blink");
                return;
            }
        }
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    protected boolean shouldDespawnInPeaceful() {
        return true;
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        triggerAnim("corps", "attack");
        return super.doHurtTarget(target);
    }

    @Override
    protected void registerAnimations(AnimatableManager.ControllerRegistrar controllers) {
        AnimationController<EchoEntity> c = new AnimationController<>(this, "corps", 5, state -> {
            state.setAndContinue(state.isMoving() ? WALK : IDLE);
            return PlayState.CONTINUE;
        });
        c.triggerableAnim("attack", RawAnimation.begin().thenPlay("attack"));
        c.triggerableAnim("blink", RawAnimation.begin().thenPlay("blink"));
        controllers.add(c);
    }
}
