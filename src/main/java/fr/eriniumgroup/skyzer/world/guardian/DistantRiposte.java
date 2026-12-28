package fr.eriniumgroup.skyzer.world.guardian;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Riposte commune des boss. Un joueur perché, en vol ou retranché hors d'atteinte pendant cinq secondes reçoit un trait ;
 * si un obstacle l'arrête, il est frappé à travers l'abri : pas de victoire sans riposte.
 */
public final class DistantRiposte {

    private static final int PATIENCE = 100;

    private final Mob boss;
    private final Runnable gesture;
    private final float pitch;
    private final AbilityClock clock = new AbilityClock(60);
    private int unreachable;

    /** @param gesture animation d'attaque du boss ; {@code pitch} : hauteur du son du trait */
    public DistantRiposte(Mob boss, Runnable gesture, float pitch) {
        this.boss = boss;
        this.gesture = gesture;
        this.pitch = pitch;
    }

    public void reset() {
        unreachable = 0;
    }

    /**
     * Un tick de combat.
     *
     * @param reached le boss atteint sa cible par ses propres attaques
     * @param through cette cible peut être frappée à travers un abri
     */
    public void tick(ServerLevel level, LivingEntity target, boolean reached, double cooldownFactor, boolean through) {
        if (reached) {
            unreachable = 0;
            return;
        }
        if (++unreachable <= PATIENCE) {
            return;
        }
        boolean clear = clearShot(level, target);
        if (!clear && !through || !clock.tryUse(level.getGameTime(), cooldownFactor)) {
            return;
        }
        float damage = (float) boss.getAttributeValue(Attributes.ATTACK_DAMAGE) * 0.5F;
        if (clear) {
            shoot(level, target, damage);
        } else if (target instanceof ServerPlayer p) {
            gesture.run();
            level.sendParticles(ParticleTypes.END_ROD, p.getX(), p.getY() + 1, p.getZ(), 20, 0.3, 0.6, 0.3, 0.05);
            boss.playSound(SoundEvents.BLAZE_SHOOT, 1.0F, 0.7F);
            p.hurt(boss.damageSources().mobAttack(boss), damage);
        }
    }

    public void shoot(ServerLevel level, LivingEntity target, float damage) {
        gesture.run();
        Vec3 from = origin();
        Vec3 dir = middle(target).subtract(from).normalize();
        level.addFreshEntity(new StarBolt(level, boss, from.add(dir.scale(boss.getBbWidth())), dir, damage));
        boss.playSound(SoundEvents.BLAZE_SHOOT, 1.0F, pitch);
    }

    private Vec3 origin() {
        return new Vec3(boss.getX(), boss.getY() + boss.getBbHeight() * 0.7, boss.getZ());
    }

    private static Vec3 middle(LivingEntity target) {
        return target.position().add(0, target.getBbHeight() * 0.5, 0);
    }

    /** Aucun bloc sur la trajectoire du trait (la ligne de vue entre les yeux ne suffit pas au bord d'un pilier). */
    private boolean clearShot(ServerLevel level, LivingEntity target) {
        return level.clip(new ClipContext(origin(), middle(target), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, boss))
                .getType() == HitResult.Type.MISS;
    }
}
