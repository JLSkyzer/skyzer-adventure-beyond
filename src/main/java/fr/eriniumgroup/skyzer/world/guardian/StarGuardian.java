package fr.eriniumgroup.skyzer.world.guardian;

import fr.eriniumgroup.skyzer.core.progress.SkyzerOrder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Astréon, Gardien des Étoiles (Acte III) : volant, traits stellaires, pluie d'étoiles, gravité inversée. */
public class StarGuardian extends GuardianEntity {

    private static final double HOVER = 4;
    private static final double KEEP_AWAY = 7;

    private final AbilityClock bolt = new AbilityClock(60);
    private final AbilityClock rain = new AbilityClock(300);
    private final AbilityClock blink = new AbilityClock(400);
    private final AbilityClock gravity = new AbilityClock(400);

    public StarGuardian(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    @Override
    public SkyzerOrder order() {
        return SkyzerOrder.ETOILES;
    }

    @Override
    public float[] phaseThresholds() {
        return new float[]{0.6f, 0.25f};
    }

    @Override
    protected GuardianConfig.Stats stats() {
        return GuardianConfig.ETOILES;
    }

    @Override
    public int spawnHeight() {
        return 5;
    }

    @Override
    protected boolean ranged() {
        return true;
    }

    @Override
    protected String movingAnimation() {
        return "fly";
    }

    private double floor() {
        return arena() == null ? getY() - HOVER : arena().getY() + 1;
    }

    private void fly(double x, double y, double z) {
        Vec3 to = new Vec3(x - getX(), y - getY(), z - getZ());
        double speed = getAttributeValue(Attributes.MOVEMENT_SPEED);
        setDeltaMovement(to.lengthSqr() < 0.04 ? Vec3.ZERO : to.normalize().scale(Math.min(speed, to.length())));
    }

    @Override
    protected void idle() {
        BlockPos core = arena();
        if (core != null) {
            fly(core.getX() + 0.5, floor() + HOVER, core.getZ() + 0.5);
        } else {
            setDeltaMovement(Vec3.ZERO);
        }
    }

    @Override
    protected void abilities(ServerLevel level, LivingEntity target, long now) {
        Vec3 away = position().subtract(target.position()).multiply(1, 0, 1);
        Vec3 side = away.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : away.normalize();
        Vec3 wanted = target.position().add(side.scale(KEEP_AWAY));
        double height = arena() == null ? target.getY() + HOVER : floor() + HOVER;
        fly(wanted.x, height, wanted.z);
        if (bolt.tryUse(now, 1) && hasLineOfSight(target)) {
            shoot(level, target, 8);
        }
        if (phase() >= 1 && rain.tryUse(now, 1)) {
            starRain(target);
        }
        if (phase() >= 1 && blink.tryUse(now, 1)) {
            blink(level);
        }
        if (phase() >= 2 && gravity.tryUse(now, 1)) {
            triggerAnim("corps", "ability_3");
            playSound(SoundEvents.BEACON_DEACTIVATE, 1.0F, 0.7F);
            for (ServerPlayer p : opponents(level)) {
                p.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 40, 1), this);
            }
        }
    }

    private void starRain(LivingEntity target) {
        triggerAnim("corps", "ability_1");
        for (int i = 0; i < 5; i++) {
            Vec3 at = target.position().add(i == 0 ? 0 : random.nextInt(11) - 5, 0, i == 0 ? 0 : random.nextInt(11) - 5);
            strike(at, 30, 2, 12, false, ParticleTypes.END_ROD);
        }
    }

    /** Saut vers un point libre de l'arène. */
    private void blink(ServerLevel level) {
        double r = range() * 0.5;
        Vec3 core = arena() == null ? position() : Vec3.atBottomCenterOf(arena());
        for (int attempt = 0; attempt < 8; attempt++) {
            double x = core.x + (random.nextDouble() * 2 - 1) * r;
            double z = core.z + (random.nextDouble() * 2 - 1) * r;
            double y = floor() + HOVER;
            if (level.hasChunkAt(BlockPos.containing(x, y, z))
                    && level.noCollision(this, getBoundingBox().move(x - getX(), y - getY(), z - getZ()))) {
                triggerAnim("corps", "ability_2");
                level.sendParticles(ParticleTypes.REVERSE_PORTAL, getX(), getY() + 1, getZ(), 30, 0.5, 1, 0.5, 0.05);
                teleportTo(x, y, z);
                return;
            }
        }
    }
}
