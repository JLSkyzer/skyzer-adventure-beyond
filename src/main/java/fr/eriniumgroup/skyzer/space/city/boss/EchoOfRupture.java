package fr.eriniumgroup.skyzer.space.city.boss;

import fr.eriniumgroup.skyzer.space.city.CityContent;
import fr.eriniumgroup.skyzer.space.city.mob.EchoEntity;
import fr.eriniumgroup.skyzer.world.entity.SkyzerGeoEntity;
import fr.eriniumgroup.skyzer.world.fauna.ThrottledMeleeGoal;
import fr.eriniumgroup.skyzer.world.guardian.AbilityClock;
import fr.eriniumgroup.skyzer.world.guardian.BossShield;
import fr.eriniumgroup.skyzer.world.guardian.DistantRiposte;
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
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * L'Écho de la Rupture, boss final : rayons de mémoire (fige deux secondes), appel d'Échos, puis l'onde de la Rupture à
 * sauter. Jamais sauvegardé ; ne casse aucun bloc.
 */
public class EchoOfRupture extends SkyzerGeoEntity implements Enemy {

    public static final float[] PHASES = {0.66f, 0.33f};
    /** Rayon du combat autour de l'autel : au-delà, ni coup porté, ni coup reçu. */
    public static final double ARENA_RADIUS = 40;
    private static final int WAVE_RADIUS = 20;
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation FLOAT = RawAnimation.begin().thenLoop("float");

    private final AbilityClock memory = new AbilityClock(140);
    private final AbilityClock call = new AbilityClock(300);
    private final AbilityClock rupture = new AbilityClock(200);
    private final List<EchoEntity> echoes = new ArrayList<>();
    private final Set<UUID> struck = new HashSet<>();
    private final DistantRiposte riposte = new DistantRiposte(this, () -> triggerAnim("corps", "attack"), 0.8F);
    @Nullable
    private BlockPos arena;
    @Nullable
    private Vec3 home;
    private int wave = -1;
    private int phase = 1;

    public EchoOfRupture(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder attributes() {
        return createAttributes().add(Attributes.MAX_HEALTH, 600).add(Attributes.ARMOR, 12)
                .add(Attributes.ATTACK_DAMAGE, 12).add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.MOVEMENT_SPEED, 0.28).add(Attributes.FOLLOW_RANGE, 48);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(2, new ThrottledMeleeGoal(this, 1.0));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 24f));
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, 10, false, false, null));
    }

    public int phase() {
        return phase;
    }

    /** À appeler une fois l'Écho à sa place : il y revient s'il sort de l'arène. */
    public void bindArena(BlockPos altar) {
        arena = altar.immutable();
        home = position();
    }

    private boolean inArena(Vec3 at) {
        return arena == null || arena.getCenter().distanceToSqr(at) <= ARENA_RADIUS * ARENA_RADIUS;
    }

    /** Reste dans l'arène, et répond à qui vole ou se cache. */
    private void hold(ServerLevel level) {
        if (home != null && !inArena(position())) {
            teleportTo(home.x, home.y, home.z);
        }
        if (getTarget() != null && !inArena(getTarget().position())) {
            setTarget(null);
        }
        if (getTarget() == null) {
            riposte.reset();
        } else {
            riposte.tick(level, getTarget(), ThrottledMeleeGoal.inReach(this, getTarget()), 1, true);
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level) || !isAlive()) {
            return;
        }
        int now = GuardianPhases.phaseFor(getHealth() / getMaxHealth(), PHASES);
        if (now != phase) {
            phase = now;
            triggerAnim("corps", "phase_change");
        }
        if (isNoAi()) {
            return;
        }
        hold(level);
        if (wave >= 0) {
            stepWave(level);
        }
        if (tickCount % 20 == 0 && getTarget() != null) {
            cast(level);
        }
    }

    private List<ServerPlayer> fighters(ServerLevel level, double radius) {
        return level.players().stream()
                .filter(p -> !p.isCreative() && !p.isSpectator() && p.isAlive() && distanceToSqr(p) < radius * radius)
                .toList();
    }

    private void cast(ServerLevel level) {
        long time = level.getGameTime();
        if (phase == 1 && memory.tryUse(time, 1)) {
            triggerAnim("corps", "ability_1");
            playSound(SoundEvents.BEACON_DEACTIVATE, 3f, 0.7f);
            for (ServerPlayer p : fighters(level, 32)) {
                if (hasLineOfSight(p)) {
                    beam(level, p);
                    p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 6));
                    p.hurt(damageSources().indirectMagic(this, this), 4f);
                }
            }
        }
        echoes.removeIf(e -> !e.isAlive());
        if (phase == 2 && echoes.isEmpty() && call.tryUse(time, 1)) {
            triggerAnim("corps", "ability_2");
            for (int i = 0; i < 3; i++) {
                EchoEntity echo = CityContent.ECHO.get().create(level);
                if (echo != null) {
                    double a = i * Math.PI * 2 / 3;
                    echo.moveTo(getX() + Math.cos(a) * 4, getY(), getZ() + Math.sin(a) * 4, 0, 0);
                    level.addFreshEntity(echo);
                    echoes.add(echo);
                }
            }
        }
        if (phase == 3 && wave < 0 && rupture.tryUse(time, 1)) {
            triggerAnim("corps", "ability_3");
            playSound(SoundEvents.WARDEN_SONIC_CHARGE, 3f, 0.8f);
            wave = 0;
            struck.clear();
        }
    }

    private void beam(ServerLevel level, ServerPlayer p) {
        Vec3 from = position().add(0, getBbHeight() * 0.7, 0);
        Vec3 step = p.position().add(0, 1, 0).subtract(from);
        int n = (int) Math.min(48, step.length() * 2);
        for (int i = 1; i <= n; i++) {
            Vec3 at = from.add(step.scale((double) i / n));
            level.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 1, 0, 0, 0, 0);
        }
    }

    /** Une seconde de charge, puis l'anneau grandit d'un demi-bloc par tick ; on l'évite en sautant. */
    private void stepWave(ServerLevel level) {
        wave++;
        if (wave <= 20) {
            return;
        }
        double r = (wave - 20) * 0.5;
        for (int i = 0; i < 48; i++) {
            double a = i * Math.PI / 24;
            level.sendParticles(ParticleTypes.REVERSE_PORTAL, getX() + Math.cos(a) * r, getY() + 0.2,
                    getZ() + Math.sin(a) * r, 1, 0, 0, 0, 0);
        }
        for (ServerPlayer p : fighters(level, WAVE_RADIUS)) {
            double d = Math.hypot(p.getX() - getX(), p.getZ() - getZ());
            if (Math.abs(d - r) < 0.8 && p.getY() - getY() < 0.4 && struck.add(p.getUUID())) {
                p.hurt(damageSources().indirectMagic(this, this), 12f);
                p.knockback(1.0, getX() - p.getX(), getZ() - p.getZ());
                p.hurtMarked = true;
            }
        }
        if (r >= WAVE_RADIUS) {
            wave = -1;
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        echoes.forEach(Entity::discard);
        echoes.clear();
        super.remove(reason);
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        triggerAnim("corps", "attack");
        return super.doHurtTarget(target);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.is(DamageTypeTags.IS_FREEZING) || isNoAi() && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                || !level().isClientSide && arena != null && BossShield.ignores(source, this::inArena)) {
            return false;
        }
        return super.hurt(source, amount);
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public boolean canFreeze() {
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
        return false;
    }

    @Override
    protected void registerAnimations(AnimatableManager.ControllerRegistrar controllers) {
        AnimationController<EchoOfRupture> c = new AnimationController<>(this, "corps", 5, state -> {
            state.setAndContinue(state.isMoving() ? FLOAT : IDLE);
            return PlayState.CONTINUE;
        });
        for (String name : new String[] {"attack", "ability_1", "ability_2", "ability_3", "phase_change", "death"}) {
            c.triggerableAnim(name, RawAnimation.begin().thenPlay(name));
        }
        controllers.add(c);
    }
}
