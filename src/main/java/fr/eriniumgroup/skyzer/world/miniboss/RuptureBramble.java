package fr.eriniumgroup.skyzer.world.miniboss;

import fr.eriniumgroup.skyzer.relic.RelicType;
import fr.eriniumgroup.skyzer.world.entity.ai.TickThrottle;
import fr.eriniumgroup.skyzer.world.fauna.ThrottledMeleeGoal;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Roncier de la Rupture : ronces qui ralentissent ; à mi-vie, il attire les joueurs à lui. */
public class RuptureBramble extends MiniBossEntity {

    private final TickThrottle thorns = new TickThrottle(140);
    private final TickThrottle roots = new TickThrottle(200);

    public RuptureBramble(EntityType<? extends RuptureBramble> type, Level level) {
        super(type, level);
    }

    @Override
    public MiniBossKind kind() {
        return MiniBossKind.RUPTURE_BRAMBLE;
    }

    @Override
    protected BossEvent.BossBarColor barColor() {
        return BossEvent.BossBarColor.GREEN;
    }

    @Override
    protected RelicType relic() {
        return RelicType.BRAMBLE_THORN;
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        goalSelector.addGoal(2, new ThrottledMeleeGoal(this, 1.0));
    }

    @Override
    protected void abilities(ServerLevel level, LivingEntity target, long now, boolean enraged) {
        if (distanceToSqr(target) <= 16 && thorns.ready(now)) {
            act("ability");
            level.sendParticles(ParticleTypes.CRIT, getX(), getY() + 1, getZ(), 40, 2, 0.5, 2, 0.1);
            for (ServerPlayer p : opponents(level)) {
                if (distanceToSqr(p) <= 16 && hurtOpponent(p, 6)) {
                    p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 0), this);
                }
            }
        }
        if (enraged && roots.ready(now)) {
            act("ability");
            playSound(SoundEvents.AZALEA_LEAVES_BREAK, 1.5F, 0.5F);
            for (ServerPlayer p : opponents(level)) {
                double d = distanceToSqr(p);
                if (d > 4 && d <= 64) {
                    Vec3 pull = position().subtract(p.position()).normalize();
                    p.setDeltaMovement(pull.x * 0.9, 0.3, pull.z * 0.9);
                    p.hurtMarked = true;
                }
            }
        }
    }
}
