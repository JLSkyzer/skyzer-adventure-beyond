package fr.eriniumgroup.skyzer.world.miniboss;

import fr.eriniumgroup.skyzer.chronicles.objective.QuestEvent;
import fr.eriniumgroup.skyzer.chronicles.tracking.QuestEvents;
import fr.eriniumgroup.skyzer.codex.CodexItems;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.essentials.rtp.ClaimCheck;
import fr.eriniumgroup.skyzer.relic.RelicContent;
import fr.eriniumgroup.skyzer.relic.RelicType;
import fr.eriniumgroup.skyzer.world.entity.SkyzerGeoEntity;
import fr.eriniumgroup.skyzer.world.entity.ai.TickThrottle;
import fr.eriniumgroup.skyzer.world.fauna.FaunaAnimations;
import fr.eriniumgroup.skyzer.world.fauna.FaunaConfig;
import fr.eriniumgroup.skyzer.world.fauna.ThrottledMeleeGoal;
import fr.eriniumgroup.skyzer.world.guardian.BossShield;
import fr.eriniumgroup.skyzer.world.guardian.DistantRiposte;
import fr.eriniumgroup.skyzer.world.guardian.FightSettings;
import fr.eriniumgroup.skyzer.world.guardian.GuardianFight;
import fr.eriniumgroup.skyzer.world.guardian.ScalingRule;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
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
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.core.animation.AnimatableManager;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Mini-boss errant : combat partagé ({@code GuardianFight}), butin uniquement par participant, jamais rien au sol.
 * Il est sauvegardé ; relu d'une sauvegarde, il retrouve toute sa vie (la participation ne survit pas au
 * déchargement). Le registre ({@code MiniBossRegistry}) décide de sa survie.
 */
public abstract class MiniBossEntity extends SkyzerGeoEntity implements Enemy {

    /** Rayon du combat : au-delà, un coup ne compte pas. */
    public static final double FIGHT_RADIUS = 32;

    private final TickThrottle targeting = new TickThrottle(20);
    private final TickThrottle fightTick = new TickThrottle(20);
    private final DistantRiposte riposte = new DistantRiposte(this, () -> act("attack"), 1.2F);
    /** Qui l'a blessé : lui seul peut être poursuivi dans un Domaine ou frappé à travers un mur. */
    private final Set<UUID> attackers = new HashSet<>();
    @Nullable
    private GuardianFight fight;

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

    /** Un joueur chez lui, dans un Domaine, n'est pas concerné tant qu'il n'a pas attaqué. */
    private boolean concerned(ServerPlayer p) {
        return eligible(p) && (attackers.contains(p.getUUID()) || !ClaimCheck.current().isClaimed(level().dimension(), p.chunkPosition()));
    }

    /** Joueurs que le mini-boss peut viser et blesser. */
    protected List<ServerPlayer> opponents(ServerLevel level) {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer p : level.players()) {
            if (concerned(p)) {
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
        if (target != null && !(target instanceof ServerPlayer p && concerned(p))) {
            setTarget(null);
            target = null;
        }
        if (target == null) {
            riposte.reset();
            return;
        }
        abilities(level, target, now, getHealth() <= getMaxHealth() * 0.5F);
        riposte.tick(level, target, ranged() ? hasLineOfSight(target) : ThrottledMeleeGoal.inReach(this, target), 1,
                attackers.contains(target.getUUID()));
    }

    /** Attaque à distance : n'a pas besoin de s'approcher. */
    protected boolean ranged() {
        return false;
    }

    protected void shoot(ServerLevel level, LivingEntity target, float damage) {
        riposte.shoot(level, target, damage);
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
        if (!level().isClientSide && BossShield.ignores(source, at -> distanceToSqr(at) <= FIGHT_RADIUS * FIGHT_RADIUS)) {
            return false;
        }
        boolean hurt = super.hurt(source, amount);
        if (hurt && source.getEntity() instanceof ServerPlayer p) {
            attackers.add(p.getUUID());
        }
        return hurt;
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
