package fr.eriniumgroup.skyzer.world.sentinel;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;

/** Colosse sentinelle (grands complexes) : onde de choc de 4 blocs toutes les 120 ticks, balayage en mêlée. */
public final class SentinelColossus extends SentinelBase {

    private static final double SLAM_RADIUS = 4, BAR_RANGE = 32;
    private static final int SLAM_EVERY = 120;

    private final ServerBossEvent bar = new ServerBossEvent(getType().getDescription(), BossEvent.BossBarColor.YELLOW,
            BossEvent.BossBarOverlay.PROGRESS);
    private int slamCooldown = 40;

    public SentinelColossus(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder attributes() {
        return createAttributes().add(Attributes.MAX_HEALTH, 180).add(Attributes.ARMOR, 14)
                .add(Attributes.ATTACK_DAMAGE, 16).add(Attributes.MOVEMENT_SPEED, 0.2)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0).add(Attributes.FOLLOW_RANGE, 32);
    }

    @Override
    public void tick() {
        super.tick();
        if (level() instanceof ServerLevel level && tickCount % 20 == 0) {
            updateBar(level);
        }
        if (!level().isClientSide) {
            bar.setProgress(getHealth() / getMaxHealth());
        }
    }

    private void updateBar(ServerLevel level) {
        boolean shown = isAlive() && !isNoAi();
        for (ServerPlayer p : level.players()) {
            if (shown && p.distanceToSqr(this) <= BAR_RANGE * BAR_RANGE) {
                bar.addPlayer(p);
            } else {
                bar.removePlayer(p);
            }
        }
        // les joueurs partis dans une autre dimension ou déconnectés
        for (ServerPlayer p : java.util.List.copyOf(bar.getPlayers())) {
            if (p.hasDisconnected() || p.level() != level) {
                bar.removePlayer(p);
            }
        }
    }

    @Override
    protected void customServerAiStep() {
        if (slamCooldown > 0) {
            slamCooldown--;
        }
        super.customServerAiStep();
    }

    @Override
    protected void combat(LivingEntity target) {
        if (slamCooldown == 0 && distanceTo(target) <= SLAM_RADIUS && level() instanceof ServerLevel level) {
            slam(level);
            return;
        }
        getLookControl().setLookAt(target, 30f, 30f);
        if (!inReach(target)) {
            moveTowards(target);
            return;
        }
        getNavigation().stop();
        if (attackCooldown == 0) {
            sweep(target);
        }
    }

    /** Balayage : la cible, puis les autres joueurs hostiles à sa portée. */
    private void sweep(LivingEntity target) {
        attackCooldown = 20;
        triggerAnim("corps", "sweep");
        doHurtTarget(target);
        for (ServerPlayer p : level().getEntitiesOfClass(ServerPlayer.class, getBoundingBox().inflate(1.5, 0.3, 1.5))) {
            if (p != target && mayHarm(p)) {
                doHurtTarget(p);
            }
        }
    }

    private void slam(ServerLevel level) {
        slamCooldown = SLAM_EVERY;
        attackCooldown = 30;
        getNavigation().stop();
        triggerAnim("corps", "slam");
        playSound(SoundEvents.GENERIC_EXPLODE, 1.0F, 0.6F);
        level.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 0.2, getZ(), 60, 2.0, 0.1, 2.0, 0.05);
        float damage = (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * 0.75F;
        for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, getBoundingBox().inflate(SLAM_RADIUS, 1, SLAM_RADIUS))) {
            if (mayHarm(p) && p.hurt(level.damageSources().mobAttack(this), damage)) {
                p.knockback(1.5, getX() - p.getX(), getZ() - p.getZ());
                p.hurtMarked = true;
            }
        }
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bar.removePlayer(player);
    }

    @Override
    public void remove(Entity.RemovalReason reason) {
        super.remove(reason);
        bar.removeAllPlayers();
    }

    @Override
    protected void registerAnimations(AnimatableManager.ControllerRegistrar controllers) {
        AnimationController<SentinelBase> c = bodyController();
        c.triggerableAnim("slam", RawAnimation.begin().thenPlay("slam"));
        c.triggerableAnim("sweep", RawAnimation.begin().thenPlay("sweep"));
        controllers.add(c);
    }
}
