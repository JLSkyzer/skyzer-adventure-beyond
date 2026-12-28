package fr.eriniumgroup.skyzer.space.city.mob;

import fr.eriniumgroup.skyzer.space.city.CityContent;
import fr.eriniumgroup.skyzer.world.entity.SkyzerGeoEntity;
import fr.eriniumgroup.skyzer.world.fauna.ThrottledMeleeGoal;
import fr.eriniumgroup.skyzer.world.guardian.AbilityClock;
import fr.eriniumgroup.skyzer.world.guardian.BossShield;
import fr.eriniumgroup.skyzer.world.guardian.GuardianPhases;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;

import java.util.ArrayList;
import java.util.List;

/**
 * Gardienne des Jardins gelés : trois phases (ronces de givre, pluie d'éclats, brouteurs corrompus). Jamais
 * sauvegardée : un arrêt en plein combat ne laisse rien derrière lui.
 */
public class FrostWarden extends SkyzerGeoEntity implements Enemy {

    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("walk");

    private static final double ARENA_RADIUS = 32;

    @Nullable
    private BlockPos arena;
    private final AbilityClock brambles = new AbilityClock(160);
    private final AbilityClock shards = new AbilityClock(120);
    private final AbilityClock call = new AbilityClock(400);
    private final List<CrystalGrazer> called = new ArrayList<>();

    public FrostWarden(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder attributes() {
        return createAttributes().add(Attributes.MAX_HEALTH, 220).add(Attributes.ATTACK_DAMAGE, 9)
                .add(Attributes.ARMOR, 6).add(Attributes.KNOCKBACK_RESISTANCE, 0.9)
                .add(Attributes.MOVEMENT_SPEED, 0.26).add(Attributes.FOLLOW_RANGE, 32);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(2, new ThrottledMeleeGoal(this, 1.0));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 16f));
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, 10, false, false, null));
    }

    /** Les coups venus de plus loin que {@link #ARENA_RADIUS} autour du phare ne comptent pas. */
    public void bindArena(BlockPos beacon) {
        arena = beacon.immutable();
    }

    public int phase() {
        return GuardianPhases.phaseFor(getHealth() / getMaxHealth(), new float[] {0.66f, 0.33f});
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel level) || getTarget() == null || tickCount % 20 != 0) {
            return;
        }
        long now = level.getGameTime();
        int phase = phase();
        if (getTarget() instanceof ServerPlayer target && brambles.tryUse(now, 1)) {
            AreaEffectCloud cloud = new AreaEffectCloud(level, target.getX(), target.getY(), target.getZ());
            cloud.setOwner(this);
            cloud.setRadius(3.5f);
            cloud.setDuration(100);
            cloud.setParticle(ParticleTypes.SNOWFLAKE);
            cloud.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 2));
            level.addFreshEntity(cloud);
            triggerAnim("corps", "ability_1");
        }
        if (phase >= 2 && shards.tryUse(now, 1)) {
            triggerAnim("corps", "ability_2");
            playSound(SoundEvents.GLASS_BREAK, 2f, 0.6f);
            for (ServerPlayer p : level.players()) {
                if (!p.isCreative() && !p.isSpectator() && distanceToSqr(p) < 24 * 24) {
                    level.sendParticles(ParticleTypes.ITEM_SNOWBALL, p.getX(), p.getY() + 3, p.getZ(), 30, 0.6, 1, 0.6, 0);
                    p.hurt(damageSources().indirectMagic(this, this), 4f);
                }
            }
        }
        if (phase >= 3) {
            called.removeIf(g -> !g.isAlive());
            if (called.isEmpty() && call.tryUse(now, 1)) {
                triggerAnim("corps", "ability_3");
                for (int i = 0; i < 2; i++) {
                    CrystalGrazer g = CityContent.CRYSTAL_GRAZER.get().create(level);
                    if (g != null) {
                        g.moveTo(getX() + (i == 0 ? 2 : -2), getY(), getZ(), getYRot(), 0);
                        g.corrupt();
                        level.addFreshEntity(g);
                        called.add(g);
                    }
                }
            }
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        called.forEach(Entity::discard);
        called.clear();
        super.remove(reason);
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        triggerAnim("corps", "attack");
        return super.doHurtTarget(target);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.is(DamageTypeTags.IS_FREEZING) || !level().isClientSide && arena != null
                && BossShield.ignores(source, at -> arena.getCenter().distanceToSqr(at) <= ARENA_RADIUS * ARENA_RADIUS)) {
            return false;
        }
        return super.hurt(source, amount);
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    protected boolean shouldDropLoot() {
        return false; // butin par participant, donné par GuardianFight
    }

    @Override
    protected void registerAnimations(AnimatableManager.ControllerRegistrar controllers) {
        AnimationController<FrostWarden> c = new AnimationController<>(this, "corps", 5, state -> {
            state.setAndContinue(state.isMoving() ? WALK : IDLE);
            return PlayState.CONTINUE;
        });
        for (String name : new String[] {"attack", "ability_1", "ability_2", "ability_3"}) {
            c.triggerableAnim(name, RawAnimation.begin().thenPlay(name));
        }
        controllers.add(c);
    }
}
