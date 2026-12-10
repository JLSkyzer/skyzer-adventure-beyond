package fr.eriniumgroup.skyzer.world.sentinel;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Rayon de Sève : un lancer de rayon de 16 blocs, dessiné par des particules envoyées par le serveur. */
final class SapBeam {

    static final double LENGTH = 16;

    private SapBeam() {}

    /** @return vrai si la cible a été touchée */
    static boolean fire(SentinelBase shooter, LivingEntity target) {
        if (!(shooter.level() instanceof ServerLevel level)) {
            return false;
        }
        Vec3 from = shooter.getEyePosition();
        Vec3 to = target.getBoundingBox().getCenter();
        if (from.distanceTo(to) > LENGTH) {
            return false;
        }
        HitResult hit = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, shooter));
        Vec3 end = hit.getType() == HitResult.Type.MISS ? to : hit.getLocation();
        Vec3 step = end.subtract(from);
        int n = Math.max(1, (int) (step.length() * 2));
        for (int i = 1; i <= n; i++) {
            Vec3 at = from.add(step.scale(i / (double) n));
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, at.x, at.y, at.z, 1, 0, 0, 0, 0);
        }
        shooter.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.5F, 0.6F);
        if (hit.getType() != HitResult.Type.MISS) {
            return false;
        }
        float damage = (float) shooter.getAttributeValue(Attributes.ATTACK_DAMAGE);
        if (!target.hurt(level.damageSources().indirectMagic(shooter, shooter), damage)) {
            return false;
        }
        target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 1), shooter);
        return true;
    }
}
