package fr.eriniumgroup.skyzer.world.miniboss;

import fr.eriniumgroup.skyzer.relic.RelicType;
import fr.eriniumgroup.skyzer.world.entity.ai.TickThrottle;
import fr.eriniumgroup.skyzer.world.fauna.ThrottledMeleeGoal;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Automate dévoyé : charge en ligne droite ; à mi-vie, une surtension qui projette. */
public class RogueAutomaton extends MiniBossEntity {

    private static final int CHARGE_TICKS = 20;

    private final TickThrottle charge = new TickThrottle(160);
    private final TickThrottle surge = new TickThrottle(220);
    private final Set<UUID> struck = new HashSet<>();
    private Vec3 direction = Vec3.ZERO;
    private int charging;

    public RogueAutomaton(EntityType<? extends RogueAutomaton> type, Level level) {
        super(type, level);
    }

    @Override
    public MiniBossKind kind() {
        return MiniBossKind.ROGUE_AUTOMATON;
    }

    @Override
    protected BossEvent.BossBarColor barColor() {
        return BossEvent.BossBarColor.YELLOW;
    }

    @Override
    protected RelicType relic() {
        return RelicType.ROGUE_CORE;
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        goalSelector.addGoal(2, new ThrottledMeleeGoal(this, 1.0));
    }

    @Override
    protected void abilities(ServerLevel level, LivingEntity target, long now, boolean enraged) {
        if (charging > 0) {
            charging--;
            setDeltaMovement(direction.x * 0.7, getDeltaMovement().y, direction.z * 0.7);
            for (ServerPlayer p : opponents(level)) {
                if (getBoundingBox().inflate(0.3).intersects(p.getBoundingBox()) && struck.add(p.getUUID())) {
                    doHurtTarget(p);
                }
            }
        } else {
            double d = distanceToSqr(target);
            if (d >= 16 && d <= 256 && onGround() && charge.ready(now)) {
                direction = new Vec3(target.getX() - getX(), 0, target.getZ() - getZ()).normalize();
                charging = CHARGE_TICKS;
                struck.clear();
                act("ability");
                playSound(SoundEvents.PISTON_EXTEND, 1.5F, 0.6F);
            }
        }
        if (enraged && distanceToSqr(target) <= 25 && surge.ready(now)) {
            act("ability");
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 1.5, getZ(), 60, 2.5, 0.8, 2.5, 0.2);
            playSound(SoundEvents.LIGHTNING_BOLT_IMPACT, 1.0F, 1.4F);
            for (ServerPlayer p : opponents(level)) {
                if (distanceToSqr(p) <= 25 && hurtOpponent(p, 6)) {
                    p.setDeltaMovement(p.getDeltaMovement().add(0, 0.5, 0));
                    p.hurtMarked = true;
                }
            }
        }
    }
}
