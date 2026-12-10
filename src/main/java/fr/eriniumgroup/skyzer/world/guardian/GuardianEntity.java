package fr.eriniumgroup.skyzer.world.guardian;

import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.core.progress.SkyzerOrder;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.world.entity.SkyzerGeoEntity;
import fr.eriniumgroup.skyzer.world.entity.ai.TickThrottle;
import fr.eriniumgroup.skyzer.world.guardian.arena.ArenaCoreBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Gardien de la Rupture. Lié à un cœur d'arène : il n'est ni sauvegardé, ni abattable depuis l'extérieur de l'arène
 * ou pendant son sommeil ; il vise le joueur le plus proche et se déplace en ligne droite, sans recherche de chemin.
 */
public abstract class GuardianEntity extends SkyzerGeoEntity {

    private static final EntityDataAccessor<Integer> PHASE =
            SynchedEntityData.defineId(GuardianEntity.class, EntityDataSerializers.INT);
    /** Portée d'un Gardien sans arène (créé par le staff). */
    private static final double LOOSE_RANGE = 24;
    private static final int UNREACHABLE_BEFORE_BOLT = 100;

    /** Frappe annoncée : particules jusqu'à {@code when}, puis dégâts autour du point marqué. */
    private record Strike(Vec3 at, long when, double radius, float damage, boolean slows, ParticleOptions particle) {
    }

    private final TickThrottle targeting = new TickThrottle(20);
    private final AbilityClock fallback = new AbilityClock(60);
    private final List<Strike> strikes = new ArrayList<>();
    @Nullable
    private BlockPos arena;
    private int unreachable;
    protected int attackCooldown;

    protected GuardianEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        setCanPickUpLoot(false);
        xpReward = 100;
    }

    public static AttributeSupplier.Builder attributes(double health, double damage, double armor, double speed) {
        return createAttributes().add(Attributes.MAX_HEALTH, health).add(Attributes.ATTACK_DAMAGE, damage)
                .add(Attributes.ARMOR, armor).add(Attributes.MOVEMENT_SPEED, speed)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0).add(Attributes.FOLLOW_RANGE, 32);
    }

    public abstract SkyzerOrder order();

    public abstract float[] phaseThresholds();

    protected abstract GuardianConfig.Stats stats();

    /** Attaques de la phase courante ; appelé chaque tick avec une cible. */
    protected abstract void abilities(ServerLevel level, LivingEntity target, long now);

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(PHASE, 0);
    }

    public int phase() {
        return entityData.get(PHASE);
    }

    public void bindArena(BlockPos core) {
        this.arena = core.immutable();
    }

    @Nullable
    public BlockPos arena() {
        return arena;
    }

    public void setDormant(boolean dormant) {
        if (dormant == isNoAi()) {
            return;
        }
        setNoAi(dormant);
        if (dormant) {
            setTarget(null);
            setDeltaMovement(Vec3.ZERO);
            strikes.clear();
            unreachable = 0;
            resetAbilities();
        }
    }

    /** Capacité en cours à abandonner quand le Gardien s'endort. */
    protected void resetAbilities() {
    }

    /** Applique la configuration (vie, dégâts, armure, vitesse) à un Gardien neuf. */
    public void applyConfig() {
        try {
            GuardianConfig.Stats s = stats();
            set(Attributes.MAX_HEALTH, s.maxHealth().get());
            set(Attributes.ATTACK_DAMAGE, s.attackDamage().get());
            set(Attributes.ARMOR, s.armor().get());
            set(Attributes.MOVEMENT_SPEED, s.speed().get());
        } catch (IllegalStateException e) {
            // configuration pas chargée : valeurs d'attributs par défaut
        }
        setHealth(getMaxHealth());
    }

    private void set(Attribute attribute, double value) {
        AttributeInstance i = getAttribute(attribute);
        if (i != null) {
            i.setBaseValue(value);
        }
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason,
                                        @Nullable SpawnGroupData data, @Nullable CompoundTag tag) {
        SpawnGroupData out = super.finalizeSpawn(level, difficulty, reason, data, tag);
        applyConfig();
        return out;
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 12f));
    }

    private Vec3 anchor() {
        return arena == null ? position() : Vec3.atBottomCenterOf(arena);
    }

    protected double range() {
        if (arena == null) {
            return LOOSE_RANGE;
        }
        try {
            return GuardianConfig.ARENA_RADIUS.get();
        } catch (IllegalStateException e) {
            return LOOSE_RANGE;
        }
    }

    private boolean inArena(Vec3 at) {
        double r = range();
        return anchor().distanceToSqr(at) <= r * r;
    }

    private boolean eligible(ServerPlayer p) {
        return Guard.realPlayer(p) && p.isAlive() && !p.isCreative() && !p.isSpectator() && p.level() == level()
                && inArena(p.position());
    }

    /** Joueurs que le Gardien peut viser et blesser. */
    protected List<ServerPlayer> opponents(ServerLevel level) {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer p : level.players()) {
            if (eligible(p)) {
                out.add(p);
            }
        }
        return out;
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && isAlive()) {
            updatePhase();
        }
    }

    private void updatePhase() {
        int now = GuardianPhases.phaseFor(getHealth() / getMaxHealth(), phaseThresholds());
        if (now <= phase()) {
            return;
        }
        entityData.set(PHASE, now);
        triggerAnim("corps", "phase_change");
        onPhase(now);
        GuardianFight fight = GuardianFight.of(this);
        if (fight != null) {
            fight.bar().getPlayers().forEach(p -> p.displayClientMessage(Texts.tr("guardian.phase", getDisplayName()), true));
        }
    }

    protected void onPhase(int phase) {
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        ServerLevel level = (ServerLevel) level();
        long now = level.getGameTime();
        if (attackCooldown > 0) {
            attackCooldown--;
        }
        if (arena != null && !inArena(position())) {
            teleportTo(arena.getX() + 0.5, arena.getY() + spawnHeight(), arena.getZ() + 0.5);
        }
        if (targeting.ready(now)) {
            chooseTarget(level);
        }
        LivingEntity target = getTarget();
        if (target != null && !(target instanceof ServerPlayer p && eligible(p))) {
            setTarget(null);
            target = null;
        }
        resolveStrikes(level, now);
        if (target == null) {
            unreachable = 0;
            idle();
            return;
        }
        getLookControl().setLookAt(target, 30f, 30f);
        abilities(level, target, now);
        distantRiposte(level, target, now);
    }

    private void chooseTarget(ServerLevel level) {
        ServerPlayer best = null;
        for (ServerPlayer p : opponents(level)) {
            if (best == null || distanceToSqr(p) < distanceToSqr(best)) {
                best = p;
            }
        }
        setTarget(best);
    }

    /**
     * Un joueur perché ou retranché hors d'atteinte reçoit un trait à distance ; si un obstacle arrête le trait, il
     * est frappé à travers l'abri : pas de victoire sans riposte.
     */
    private void distantRiposte(ServerLevel level, LivingEntity target, long now) {
        if (ranged() ? hasLineOfSight(target) : inReach(target)) {
            unreachable = 0;
            return;
        }
        if (++unreachable <= UNREACHABLE_BEFORE_BOLT || !fallback.tryUse(now, cooldownFactor())) {
            return;
        }
        float damage = (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * 0.5F;
        if (clearShot(level, target)) {
            shoot(level, target, damage);
        } else if (target instanceof ServerPlayer p) {
            triggerAnim("corps", "attack");
            level.sendParticles(ParticleTypes.END_ROD, p.getX(), p.getY() + 1, p.getZ(), 20, 0.3, 0.6, 0.3, 0.05);
            playSound(SoundEvents.BLAZE_SHOOT, 1.0F, 0.7F);
            hurtOpponent(p, damage);
        }
    }

    private Vec3 boltOrigin() {
        return new Vec3(getX(), getY() + getBbHeight() * 0.7, getZ());
    }

    /** Aucun bloc sur la trajectoire du trait (la ligne de vue entre les yeux ne suffit pas au bord d'un pilier). */
    private boolean clearShot(ServerLevel level, LivingEntity target) {
        return level.clip(new ClipContext(boltOrigin(), target.position().add(0, target.getBbHeight() * 0.5, 0),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS;
    }

    protected boolean ranged() {
        return false;
    }

    protected double cooldownFactor() {
        return 1;
    }

    /** Hauteur d'apparition au-dessus du cœur d'arène. */
    public int spawnHeight() {
        return 2;
    }

    protected void shoot(ServerLevel level, LivingEntity target, float damage) {
        triggerAnim("corps", "attack");
        Vec3 from = boltOrigin();
        Vec3 dir = target.position().add(0, target.getBbHeight() * 0.5, 0).subtract(from).normalize();
        level.addFreshEntity(new StarBolt(level, this, from.add(dir.scale(getBbWidth())), dir, damage));
        playSound(SoundEvents.BLAZE_SHOOT, 1.0F, 1.4F);
    }

    protected boolean inReach(LivingEntity target) {
        return getBoundingBox().inflate(1.0, 0.5, 1.0).intersects(target.getBoundingBox()) && hasLineOfSight(target);
    }

    /** Corps à corps : s'approche en ligne droite et frappe toutes les 20 ticks. */
    protected void melee(LivingEntity target) {
        if (!inReach(target)) {
            getMoveControl().setWantedPosition(target.getX(), target.getY(), target.getZ(), 1.0);
            return;
        }
        if (attackCooldown == 0) {
            attackCooldown = (int) Math.max(1, 20 * cooldownFactor());
            triggerAnim("corps", "attack");
            doHurtTarget(target);
        }
    }

    protected void idle() {
        if (arena != null && distanceToSqr(Vec3.atBottomCenterOf(arena)) > 9) {
            getMoveControl().setWantedPosition(arena.getX() + 0.5, arena.getY(), arena.getZ() + 0.5, 1.0);
        }
    }

    protected boolean hurtOpponent(ServerPlayer p, float damage) {
        return p.hurt(damageSources().mobAttack(this), damage);
    }

    protected void strike(Vec3 at, int delayTicks, double radius, float damage, boolean slows, ParticleOptions particle) {
        strikes.add(new Strike(at, level().getGameTime() + delayTicks, radius, damage, slows, particle));
    }

    private void resolveStrikes(ServerLevel level, long now) {
        for (Iterator<Strike> it = strikes.iterator(); it.hasNext(); ) {
            Strike s = it.next();
            if (now < s.when()) {
                level.sendParticles(s.particle(), s.at().x, s.at().y + 0.1, s.at().z, 4, s.radius() * 0.4, 0.05,
                        s.radius() * 0.4, 0.0);
                continue;
            }
            it.remove();
            level.sendParticles(ParticleTypes.EXPLOSION, s.at().x, s.at().y + 0.3, s.at().z, 3, 0.4, 0.2, 0.4, 0.0);
            for (ServerPlayer p : opponents(level)) {
                if (p.position().distanceToSqr(s.at()) <= s.radius() * s.radius() && hurtOpponent(p, s.damage())
                        && s.slows()) {
                    p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1), this);
                }
            }
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!level().isClientSide && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            if (isNoAi()) {
                return false;
            }
            // hors de l'arène, le Gardien ne peut pas répondre : le coup ne compte pas
            Entity attacker = source.getEntity();
            if (arena != null && attacker instanceof Player p && !inArena(p.position())) {
                return false;
            }
        }
        return super.hurt(source, amount);
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return source.is(DamageTypes.IN_WALL) || source.is(DamageTypeTags.IS_FALL) || source.is(DamageTypeTags.IS_DROWNING)
                || source.is(DamageTypes.CRAMMING) || super.isInvulnerableTo(source);
    }

    @Override
    public void die(DamageSource source) {
        boolean before = dead;
        super.die(source);
        if (!before && dead && arena != null && level() instanceof ServerLevel level
                && level.hasChunkAt(arena) && level.getBlockEntity(arena) instanceof ArenaCoreBlockEntity core) {
            core.onGuardianDeath(this);
        }
    }

    // un Gardien n'est ni sauvegardé, ni emporté, ni vidé au sol

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    protected boolean shouldDropLoot() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public void checkDespawn() {
    }

    @Override
    public boolean canChangeDimensions() {
        return false;
    }

    @Override
    public boolean startRiding(Entity vehicle, boolean force) {
        return false;
    }

    @Override
    public boolean canBeLeashed(Player player) {
        return false;
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    protected void registerAnimations(AnimatableManager.ControllerRegistrar controllers) {
        AnimationController<GuardianEntity> c = new AnimationController<>(this, "corps", 5, state -> {
            if (isDeadOrDying()) {
                return state.setAndContinue(RawAnimation.begin().thenPlay("death"));
            }
            state.setAndContinue(RawAnimation.begin().thenLoop(state.isMoving() ? movingAnimation() : "idle"));
            return PlayState.CONTINUE;
        });
        for (String name : new String[]{"attack", "ability_1", "ability_2", "ability_3", "phase_change"}) {
            c.triggerableAnim(name, RawAnimation.begin().thenPlay(name));
        }
        controllers.add(c);
    }

    protected String movingAnimation() {
        return "walk";
    }
}
