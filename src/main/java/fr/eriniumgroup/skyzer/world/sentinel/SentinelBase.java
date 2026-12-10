package fr.eriniumgroup.skyzer.world.sentinel;

import fr.eriniumgroup.skyzer.world.WorldConfig;
import fr.eriniumgroup.skyzer.world.entity.SkyzerGeoEntity;
import fr.eriniumgroup.skyzer.world.entity.ai.TickThrottle;
import fr.eriniumgroup.skyzer.world.ruin.RuinEvents;
import fr.eriniumgroup.skyzer.world.ruin.RuinKey;
import fr.eriniumgroup.skyzer.world.ruin.RuinTracker;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Base des Sentinelles (M17 l'étend). Endormie sans joueur à 48 blocs ; cible relue toutes les 20 ticks ; un chemin
 * recalculé au plus toutes les 20 ticks ; retour à son poste au-delà de 24 blocs. Aucun but de ciblage vanilla : seule
 * {@link SentinelHostility} désigne un ennemi.
 */
public abstract class SentinelBase extends SkyzerGeoEntity {

    public static final double SLEEP_RANGE = 48;
    private static final double LEASH = 24;
    private static final int MAX_PROVOKERS = 16;

    protected static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    protected static final RawAnimation WALK = RawAnimation.begin().thenLoop("walk");
    protected static final RawAnimation DORMANT = RawAnimation.begin().thenLoop("dormant");

    private final TickThrottle sleepCheck = new TickThrottle(40);
    private final TickThrottle targeting = new TickThrottle(20);
    private final TickThrottle pathing = new TickThrottle(20);
    private final TickThrottle ruinLookup = new TickThrottle(200);
    private final Set<UUID> provokers = new LinkedHashSet<>();
    @Nullable
    private BlockPos home;
    @Nullable
    private RuinKey ruin;
    private boolean ruinLookedUp;
    protected int attackCooldown;

    protected SentinelBase(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        setCanPickUpLoot(false);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 8f));
    }

    public void setHome(BlockPos pos) {
        this.home = pos.immutable();
    }

    @Nullable
    public BlockPos home() {
        return home;
    }

    @Nullable
    public RuinKey ruin() {
        return ruin;
    }

    public void setRuin(@Nullable RuinKey key) {
        this.ruin = key;
        this.ruinLookedUp = true;
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason,
                                        @Nullable SpawnGroupData data, @Nullable CompoundTag tag) {
        SpawnGroupData out = super.finalizeSpawn(level, difficulty, reason, data, tag);
        scale(Attributes.MAX_HEALTH, multiplier(true));
        scale(Attributes.ATTACK_DAMAGE, multiplier(false));
        setHealth(getMaxHealth());
        if (home == null) {
            setHome(blockPosition());
        }
        return out;
    }

    private static double multiplier(boolean health) {
        try {
            return health ? WorldConfig.SENTINEL_HEALTH.get() : WorldConfig.SENTINEL_DAMAGE.get();
        } catch (IllegalStateException e) {
            return 1.0;
        }
    }

    private void scale(net.minecraft.world.entity.ai.attributes.Attribute attribute, double factor) {
        AttributeInstance i = getAttribute(attribute);
        if (i != null) {
            i.setBaseValue(i.getBaseValue() * factor);
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && isAlive() && sleepCheck.ready(level().getGameTime())) {
            updateSleep();
        }
    }

    /** L'état endormi est le drapeau {@code NoAI}, déjà synchronisé au client et sauvegardé. */
    private void updateSleep() {
        boolean someone = level().getNearestPlayer(getX(), getY(), getZ(), SLEEP_RANGE, EntitySelector.NO_SPECTATORS) != null;
        if (someone == isNoAi()) {
            setNoAi(!someone);
            if (someone) {
                triggerAnim("corps", "wake");
            } else {
                setTarget(null);
                getNavigation().stop();
            }
        }
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        long now = level().getGameTime();
        if (!ruinLookedUp && home != null && ruinLookup.ready(now) && level() instanceof ServerLevel server) {
            RuinKey.at(server, home).ifPresent(this::setRuin);
        }
        if (attackCooldown > 0) {
            attackCooldown--;
        }
        if (targeting.ready(now)) {
            chooseTarget(now);
        }
        LivingEntity target = getTarget();
        if (target != null && (!target.isAlive() || target.level() != level()
                || target instanceof Player p && (p.isCreative() || p.isSpectator()))) {
            setTarget(null);
            target = null;
        }
        // un provocateur se poursuit aussi loin qu'il peut la frapper, sinon la laisse l'offrirait à ses flèches
        double leash = target != null && provokers.contains(target.getUUID()) ? SentinelHostility.ALERT_RANGE : LEASH;
        if (home != null && distanceToSqr(home.getX() + 0.5, home.getY(), home.getZ() + 0.5) > leash * leash) {
            setTarget(null);
            returnHome();
        } else if (target != null) {
            combat(target);
        } else {
            idle();
        }
    }

    private void chooseTarget(long now) {
        if (!(level() instanceof ServerLevel server)) {
            return;
        }
        RuinTracker tracker = ruin == null ? null : RuinTracker.get(server.getServer());
        boolean alert = tracker != null && tracker.alertUntil(ruin) > now;
        double best = Double.MAX_VALUE;
        ServerPlayer chosen = null;
        for (ServerPlayer p : server.players()) {
            double d = distanceToSqr(p);
            double range = SentinelHostility.range(alert, provokers.contains(p.getUUID()));
            if (d <= range * range && d < best && p.isAlive()
                    && (targets(tracker, alert, p) || hostileTo(p) && !p.isCreative() && !p.isSpectator())) {
                best = d;
                chosen = p;
            }
        }
        setTarget(chosen);
    }

    /** Hostilité propre à une variante (M17 : Sentinelle d'élite), en plus des règles des Ruines. */
    protected boolean hostileTo(ServerPlayer p) {
        return false;
    }

    private boolean targets(@Nullable RuinTracker tracker, boolean alert, ServerPlayer p) {
        boolean pillager = tracker != null && RuinEvents.isPillager(tracker, ruin, p.getUUID());
        return SentinelHostility.shouldTarget(pillager, alert, provokers.contains(p.getUUID()),
                p.isCreative() || p.isSpectator());
    }

    /** Vrai si cette Sentinelle a le droit de s'en prendre à ce joueur (les attaques de zone épargnent les neutres). */
    protected boolean mayHarm(ServerPlayer p) {
        RuinTracker tracker = ruin == null ? null : RuinTracker.get(p.server);
        return targets(tracker, false, p);
    }

    /** Attaque de la cible ; par défaut au corps à corps. */
    protected void combat(LivingEntity target) {
        getLookControl().setLookAt(target, 30f, 30f);
        if (inReach(target)) {
            getNavigation().stop();
            if (attackCooldown == 0) {
                attackCooldown = 20;
                triggerAnim("corps", "attack");
                doHurtTarget(target);
            }
        } else {
            moveTowards(target);
        }
    }

    protected boolean inReach(LivingEntity target) {
        return getBoundingBox().inflate(0.9, 0.3, 0.9).intersects(target.getBoundingBox()) && hasLineOfSight(target);
    }

    protected void moveTowards(LivingEntity target) {
        if (pathing.ready(level().getGameTime())) {
            getNavigation().moveTo(target, 1.0);
        }
    }

    protected void moveTowards(double x, double y, double z) {
        if (pathing.ready(level().getGameTime())) {
            getNavigation().moveTo(x, y, z, 1.0);
        }
    }

    /** Sans cible : rentrer au poste. */
    protected void idle() {
        if (home != null && distanceToSqr(home.getX() + 0.5, home.getY(), home.getZ() + 0.5) > 4) {
            returnHome();
        }
    }

    protected void returnHome() {
        if (home != null) {
            moveTowards(home.getX() + 0.5, home.getY(), home.getZ() + 0.5);
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.getEntity() instanceof ServerPlayer p) {
            // endormie, elle ne se laisse pas abattre de loin par un archer hors de sa portée d'éveil
            if (isNoAi() && distanceToSqr(p) > SLEEP_RANGE * SLEEP_RANGE) {
                return false;
            }
            // hors de la zone où la laisse lui permet d'aller, et hors de sa portée : pas de tir impuni
            if (!p.isCreative() && !inDefendedZone(p) && !inReach(p)) {
                return false;
            }
            if (!p.isCreative() && provokers.size() < MAX_PROVOKERS) {
                provokers.add(p.getUUID());
            }
        }
        return super.hurt(source, amount);
    }

    private boolean inDefendedZone(ServerPlayer p) {
        double range = SentinelHostility.ALERT_RANGE;
        return home == null ? distanceToSqr(p) <= range * range
                : p.distanceToSqr(home.getX() + 0.5, home.getY(), home.getZ() + 0.5) <= range * range;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public boolean requiresCustomPersistence() {
        return true;
    }

    @Override
    public boolean canBreatheUnderwater() {
        return true;
    }

    @Override
    public boolean canBeLeashed(Player player) {
        return false;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (home != null) {
            tag.put("Home", NbtUtils.writeBlockPos(home));
        }
        if (ruin != null) {
            RuinKey.CODEC.encodeStart(NbtOps.INSTANCE, ruin).result().ifPresent(t -> tag.put("Ruin", t));
        }
        ListTag list = new ListTag();
        provokers.forEach(id -> list.add(NbtUtils.createUUID(id)));
        tag.put("Provokers", list);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Home", Tag.TAG_COMPOUND)) {
            home = NbtUtils.readBlockPos(tag.getCompound("Home"));
        }
        if (tag.contains("Ruin")) {
            RuinKey.CODEC.parse(NbtOps.INSTANCE, tag.get("Ruin")).result().ifPresent(this::setRuin);
        }
        provokers.clear();
        for (Tag id : tag.getList("Provokers", Tag.TAG_INT_ARRAY)) {
            if (provokers.size() < MAX_PROVOKERS) {
                provokers.add(NbtUtils.loadUUID(id));
            }
        }
    }

    /** Contrôleur commun : sommeil, marche, repos, plus les animations déclenchées de la sous-classe. */
    protected AnimationController<SentinelBase> bodyController() {
        AnimationController<SentinelBase> c = new AnimationController<>(this, "corps", 5, state -> {
            if (isNoAi()) {
                return state.setAndContinue(DORMANT);
            }
            state.setAndContinue(state.isMoving() ? WALK : IDLE);
            return PlayState.CONTINUE;
        });
        c.triggerableAnim("wake", RawAnimation.begin().thenPlay("wake"));
        c.triggerableAnim("attack", RawAnimation.begin().thenPlay("attack"));
        return c;
    }

    @Override
    protected void registerAnimations(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(bodyController());
    }
}
