package fr.eriniumgroup.skyzer.spawn.entity;

import fr.eriniumgroup.skyzer.protection.zone.ZoneRepel;
import fr.eriniumgroup.skyzer.world.entity.SkyzerGeoEntity;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;

import java.util.Comparator;
import java.util.List;

/** Colosse de pierre du spawn : invulnérable (sauf /kill), immobile, regarde les joueurs et réagit quand un hostile est repoussé. */
public final class SpawnSentinel extends SkyzerGeoEntity {

    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation REPEL = RawAnimation.begin().thenPlay("repel").thenLoop("idle");
    private static final double REACT_RANGE = 64;

    /** Nombre de déclenchements de l'animation {@code repel} depuis la création (vérifiable par les GameTests). */
    private int repelCount;
    private long lastRepelTick = -1_000; // pas Long.MIN_VALUE : now - MIN_VALUE déborde et ferait toujours échouer le test < 20

    public SpawnSentinel(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder attributes() {
        return createAttributes().add(Attributes.MOVEMENT_SPEED, 0.0).add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new LookAtPlayerGoal(this, Player.class, 16f));
    }

    @Override
    protected void registerAnimations(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "corps", 5, state -> state.setAndContinue(IDLE)).triggerableAnim("repel", REPEL));
    }

    public int repelCount() {
        return repelCount;
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return !source.is(DamageTypes.FELL_OUT_OF_WORLD) && !source.is(DamageTypes.GENERIC_KILL);
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public void push(Entity entity) {}

    @Override
    public void push(double x, double y, double z) {}

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public boolean requiresCustomPersistence() {
        return true;
    }

    /** Réaction à un hostile repoussé : la Sentinelle la plus proche (≤ 64 blocs) joue {@code repel} et projette des particules. */
    @SubscribeEvent
    public static void onRepelled(ZoneRepel.Repelled e) {
        if (!(e.mob().level() instanceof ServerLevel level)) {
            return;
        }
        List<SpawnSentinel> found = level.getEntitiesOfClass(SpawnSentinel.class, new AABB(e.mob().blockPosition()).inflate(REACT_RANGE));
        found.stream().min(Comparator.comparingDouble(s -> s.distanceToSqr(e.mob()))).ifPresent(s -> s.react(level, e.mob()));
    }

    private void react(ServerLevel level, Entity mob) {
        long now = level.getGameTime();
        if (now - lastRepelTick < 20) {
            return;
        }
        lastRepelTick = now;
        repelCount++;
        triggerAnim("corps", "repel");
        Vec3 from = position().add(0, 9, 0), to = mob.position().add(0, mob.getBbHeight() / 2, 0);
        Vec3 d = to.subtract(from);
        int steps = Math.max(2, (int) (d.length() / 2));
        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(mob) > REACT_RANGE * REACT_RANGE) {
                continue;
            }
            for (int i = 1; i <= steps; i++) {
                Vec3 at = from.add(d.scale(i / (double) steps));
                level.sendParticles(p, ParticleTypes.SONIC_BOOM, true, at.x, at.y, at.z, 1, 0, 0, 0, 0);
            }
            for (int i = 0; i < 12; i++) {
                double a = i * Math.PI / 6;
                level.sendParticles(p, ParticleTypes.END_ROD, true, to.x + Math.cos(a), to.y, to.z + Math.sin(a), 1, 0, 0.05, 0, 0.02);
            }
        }
    }
}
