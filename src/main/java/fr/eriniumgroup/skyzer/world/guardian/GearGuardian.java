package fr.eriniumgroup.skyzer.world.guardian;

import fr.eriniumgroup.skyzer.core.progress.SkyzerOrder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Forgeaxe, Gardien de l'Engrenage (Acte II) : charge, onde de choc, puis surchauffe. */
public class GearGuardian extends GuardianEntity {

    private static final UUID OVERHEAT = UUID.fromString("6f7d2a52-4a0b-4a63-9a3e-5d4d8b9f2c11");
    private static final double SHOCKWAVE_RADIUS = 7;

    private final AbilityClock charge = new AbilityClock(200);
    private final AbilityClock shockwave = new AbilityClock(240);
    private final Set<UUID> charged = new HashSet<>();
    private Vec3 chargeDirection = Vec3.ZERO;
    private int chargeTicks;

    public GearGuardian(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    @Override
    public SkyzerOrder order() {
        return SkyzerOrder.ENGRENAGE;
    }

    @Override
    public float[] phaseThresholds() {
        return new float[]{0.66f, 0.33f};
    }

    @Override
    protected GuardianConfig.Stats stats() {
        return GuardianConfig.ENGRENAGE;
    }

    @Override
    public boolean fireImmune() {
        return true;
    }

    @Override
    protected double cooldownFactor() {
        return phase() >= 2 ? 0.7 : 1;
    }

    @Override
    protected void onPhase(int phase) {
        AttributeInstance armor = getAttribute(Attributes.ARMOR);
        if (phase >= 2 && armor != null && armor.getModifier(OVERHEAT) == null) {
            armor.addTransientModifier(new AttributeModifier(OVERHEAT, "Surchauffe", 8, AttributeModifier.Operation.ADDITION));
        }
    }

    @Override
    protected void resetAbilities() {
        chargeTicks = 0;
    }

    @Override
    protected void abilities(ServerLevel level, LivingEntity target, long now) {
        if (chargeTicks > 0) {
            charge(level);
            return;
        }
        if (distanceTo(target) > 4 && onGround() && charge.tryUse(now, cooldownFactor())) {
            Vec3 d = target.position().subtract(position()).multiply(1, 0, 1);
            if (d.lengthSqr() > 1e-4) {
                chargeDirection = d.normalize();
                chargeTicks = 30;
                charged.clear();
                triggerAnim("corps", "ability_1");
                playSound(SoundEvents.ANVIL_LAND, 1.0F, 0.6F);
                return;
            }
        }
        melee(target);
        if (phase() >= 1 && distanceTo(target) <= SHOCKWAVE_RADIUS && shockwave.tryUse(now, cooldownFactor())) {
            shockwave(level);
        }
    }

    private void shockwave(ServerLevel level) {
        triggerAnim("corps", "ability_2");
        playSound(SoundEvents.GENERIC_EXPLODE, 1.0F, 0.6F);
        level.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 0.2, getZ(), 80, 3.5, 0.1, 3.5, 0.05);
        for (ServerPlayer p : opponents(level)) {
            if (distanceToSqr(p) <= SHOCKWAVE_RADIUS * SHOCKWAVE_RADIUS && hurtOpponent(p, 8)) {
                p.setDeltaMovement(p.getDeltaMovement().add(0, 0.6, 0));
                p.hurtMarked = true;
            }
        }
    }

    private void charge(ServerLevel level) {
        chargeTicks--;
        setDeltaMovement(chargeDirection.x * 0.9, getDeltaMovement().y, chargeDirection.z * 0.9);
        hasImpulse = true;
        for (ServerPlayer p : opponents(level)) {
            if (getBoundingBox().inflate(0.5).intersects(p.getBoundingBox()) && charged.add(p.getUUID())
                    && hurtOpponent(p, 10)) {
                p.knockback(1.5, -chargeDirection.x, -chargeDirection.z);
                p.hurtMarked = true;
            }
        }
        if (horizontalCollision) {
            chargeTicks = 0;
            setDeltaMovement(Vec3.ZERO);
        }
    }
}
