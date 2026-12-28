package fr.eriniumgroup.skyzer.world.miniboss;

import fr.eriniumgroup.skyzer.chronicles.objective.QuestEvent;
import fr.eriniumgroup.skyzer.chronicles.tracking.QuestEvents;
import fr.eriniumgroup.skyzer.codex.CodexItems;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.relic.RelicContent;
import fr.eriniumgroup.skyzer.relic.RelicType;
import fr.eriniumgroup.skyzer.world.entity.SkyzerGeoEntity;
import fr.eriniumgroup.skyzer.world.entity.ai.TickThrottle;
import fr.eriniumgroup.skyzer.world.fauna.FaunaAnimations;
import fr.eriniumgroup.skyzer.world.fauna.FaunaConfig;
import fr.eriniumgroup.skyzer.world.fauna.ThrottledMeleeGoal;
import fr.eriniumgroup.skyzer.world.guardian.FightSettings;
import fr.eriniumgroup.skyzer.world.guardian.GuardianFight;
import fr.eriniumgroup.skyzer.world.guardian.ScalingRule;
import fr.eriniumgroup.skyzer.world.guardian.StarBolt;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.core.animation.AnimatableManager;

import java.util.ArrayList;
import java.util.List;

/**
 * Mini-boss errant : combat partagé ({@code GuardianFight}), butin uniquement par participant, jamais rien au sol.
 * Il est sauvegardé ; relu d'une sauvegarde, il retrouve toute sa vie (la participation ne survit pas au
 * déchargement). Le registre ({@code MiniBossRegistry}) décide de sa survie.
 */
public abstract class MiniBossEntity extends SkyzerGeoEntity implements Enemy {

    /** Rayon du combat : au-delà, un coup ne compte pas. */
    public static final double FIGHT_RADIUS = 32;
    private static final int UNREACHABLE_BEFORE_BOLT = 100;

    private final TickThrottle targeting = new TickThrottle(20);
    private final TickThrottle fightTick = new TickThrottle(20);
    private final TickThrottle riposte = new TickThrottle(60);
    @Nullable
    private GuardianFight fight;
    private int unreachable;

    protected MiniBossEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        setCanPickUpLoot(false);
        xpReward = 60;
    }

    public static AttributeSupplier.Builder attributes(double health, double damage, double armor, double speed) {
        return createAttributes().add(Attributes.MAX_HEALTH, health).add(Attributes.ATTACK_DAMAGE, damage)
                .add(Attributes.ARMOR, armor).add(Attributes.MOVEMENT_SPEED, speed)
                .add(Attributes.FLYING_SPEED, 0.35).add(Attributes.KNOCKBACK_RESISTANCE, 0.8)
                .add(Attributes.FOLLOW_RANGE, 32);
    }

    public abstract MiniBossKind kind();

    protected abstract BossEvent.BossBarColor barColor();

    protected abstract RelicType relic();

    /** Capacités ; {@code enraged} sous la moitié de la vie. Appelé chaque tick avec une cible. */
    protected abstract void abilities(ServerLevel level, LivingEntity target, long now, boolean enraged);

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 12f));
    }

    // ---------------------------------------------------------------- combat

    @Nullable
    public GuardianFight fight() {
        return fight;
    }

    private void openFight() {
        MiniBossKind kind = kind();
        fight = new GuardianFight(this, new FightSettings(getDisplayName(), barColor(), FIGHT_RADIUS,
                new ScalingRule(0.5, 0.2, 4), 0.05,
                fr.eriniumgroup.skyzer.SkyzerBeyond.id("entities/" + kind.id()), this::extraLoot));
    }

    private List<ItemStack> extraLoot(@Nullable ServerPlayer player, RandomSource random) {
        List<ItemStack> out = new ArrayList<>();
        out.add(CodexItems.fragment("echos_errants", kind().fragment()));
        if (random.nextDouble() < FaunaConfig.read(MiniBossConfig.RELIC_CHANCE, 0.10)) {
            out.add(new ItemStack(RelicContent.item(relic())));
        }
        return out;
    }

    @Override
    public void onAddedToWorld() {
        super.onAddedToWorld();
        if (!level().isClientSide && fight == null) {
            openFight();
        }
    }

    @Override
    public void onRemovedFromWorld() {
        // la barre ne doit pas rester aux joueurs quand le chunk se décharge
        if (fight != null) {
            fight.discard();
            fight = null;
        }
        super.onRemovedFromWorld();
    }

    @Override
    public void remove(RemovalReason reason) {
        if (reason.shouldDestroy() && level() instanceof ServerLevel level) {
            MiniBossRegistry.get(level.getServer()).remove(getUUID());
        }
        super.remove(reason);
    }

    @Override
    public void die(DamageSource source) {
        boolean before = dead;
        super.die(source);
        if (!before && dead && fight != null && level() instanceof ServerLevel level) {
            fight.finish(level).forEach(id -> QuestEvents.fire(level.getServer(), id, QuestEvent.MINI_BOSS_DEFEATED));
            MiniBossRegistry.get(level.getServer()).remove(getUUID());
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (level() instanceof ServerLevel level && isAlive() && fight != null
                && fightTick.ready(level.getGameTime())) {
            fight.tick(level, blockPosition());
        }
    }

    // ---------------------------------------------------------------- ciblage et riposte

    private boolean eligible(ServerPlayer p) {
        return Guard.realPlayer(p) && p.isAlive() && !p.isCreative() && !p.isSpectator() && p.level() == level()
                && distanceToSqr(p) <= FIGHT_RADIUS * FIGHT_RADIUS;
    }

    /** Joueurs que le mini-boss peut viser et blesser. */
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
    protected void customServerAiStep() {
        super.customServerAiStep();
        ServerLevel level = (ServerLevel) level();
        long now = level.getGameTime();
        if (targeting.ready(now)) {
            ServerPlayer best = null;
            for (ServerPlayer p : opponents(level)) {
                if (best == null || distanceToSqr(p) < distanceToSqr(best)) {
                    best = p;
                }
            }
            setTarget(best);
        }
        LivingEntity target = getTarget();
        if (target != null && !(target instanceof ServerPlayer p && eligible(p))) {
            setTarget(null);
            target = null;
        }
        if (target == null) {
            unreachable = 0;
            return;
        }
        abilities(level, target, now, getHealth() <= getMaxHealth() * 0.5F);
        distantRiposte(level, target, now);
    }

    /** Attaque à distance : n'a pas besoin de s'approcher. */
    protected boolean ranged() {
        return false;
    }

    /**
     * Un joueur perché ou retranché hors d'atteinte reçoit un trait ; si un obstacle l'arrête, il est frappé à travers
     * l'abri : pas de victoire sans riposte.
     */
    private void distantRiposte(ServerLevel level, LivingEntity target, long now) {
        if (ranged() ? hasLineOfSight(target) : ThrottledMeleeGoal.inReach(this, target)) {
            unreachable = 0;
            return;
        }
        if (++unreachable <= UNREACHABLE_BEFORE_BOLT || !riposte.ready(now)) {
            return;
        }
        float damage = (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * 0.5F;
        if (clearShot(level, target)) {
            shoot(level, target, damage);
        } else if (target instanceof ServerPlayer p) {
            act("attack");
            level.sendParticles(ParticleTypes.END_ROD, p.getX(), p.getY() + 1, p.getZ(), 20, 0.3, 0.6, 0.3, 0.05);
            playSound(SoundEvents.BLAZE_SHOOT, 1.0F, 0.7F);
            hurtOpponent(p, damage);
        }
    }

    private Vec3 boltOrigin() {
        return new Vec3(getX(), getY() + getBbHeight() * 0.7, getZ());
    }

    private boolean clearShot(ServerLevel level, LivingEntity target) {
        return level.clip(new ClipContext(boltOrigin(), target.position().add(0, target.getBbHeight() * 0.5, 0),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS;
    }

    protected void shoot(ServerLevel level, LivingEntity target, float damage) {
        act("attack");
        Vec3 from = boltOrigin();
        Vec3 dir = target.position().add(0, target.getBbHeight() * 0.5, 0).subtract(from).normalize();
        level.addFreshEntity(new StarBolt(level, this, from.add(dir.scale(getBbWidth())), dir, damage));
        playSound(SoundEvents.BLAZE_SHOOT, 1.0F, 1.2F);
    }

    protected void act(String animation) {
        triggerAnim(FaunaAnimations.ACTION, animation);
    }

    protected boolean hurtOpponent(ServerPlayer p, float damage) {
        return p.hurt(damageSources().mobAttack(this), damage);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        // hors du rayon de combat, le mini-boss ne peut pas répondre : le coup ne compte pas
        if (!level().isClientSide && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                && source.getEntity() instanceof Player p && distanceToSqr(p) > FIGHT_RADIUS * FIGHT_RADIUS) {
            return false;
        }
        return super.hurt(source, amount);
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return source.is(DamageTypes.IN_WALL) || source.is(DamageTypeTags.IS_FALL) || source.is(DamageTypeTags.IS_DROWNING)
                || source.is(DamageTypes.CRAMMING) || super.isInvulnerableTo(source);
    }

    // ---------------------------------------------------------------- ni emporté, ni vidé au sol

    @Override
    protected boolean shouldDropLoot() {
        return false;
    }

    @Override
    protected boolean shouldDespawnInPeaceful() {
        return true;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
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
    public SoundSource getSoundSource() {
        return SoundSource.HOSTILE;
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setHealth(getMaxHealth());
    }

    @Override
    protected void registerAnimations(AnimatableManager.ControllerRegistrar controllers) {
        FaunaAnimations.register(controllers, this, moving -> moving ? movingAnimation() : "idle", "attack", "ability");
    }

    protected String movingAnimation() {
        return "walk";
    }
}
