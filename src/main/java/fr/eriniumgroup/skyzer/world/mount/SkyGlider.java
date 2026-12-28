package fr.eriniumgroup.skyzer.world.mount;

import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.world.fauna.FaunaAnimations;
import fr.eriniumgroup.skyzer.world.fauna.FaunaConfig;
import fr.eriniumgroup.skyzer.world.fauna.FaunaContent;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.PlayerRideableJumping;
import net.minecraft.world.entity.Saddleable;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.BreedGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.SitWhenOrderedToGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.ForgeEventFactory;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * Planeur skyzéen. Seul son propriétaire le monte. Comme tout véhicule vanilla, le vol est simulé par le client du
 * pilote ; les battements d'ailes sont comptés et sauvegardés par le serveur (se reconnecter ne les rend pas).
 */
public class SkyGlider extends TamableAnimal implements GeoEntity, PlayerRideableJumping, Saddleable {

    private static final EntityDataAccessor<Boolean> SADDLED =
            SynchedEntityData.defineId(SkyGlider.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> FLAPS =
            SynchedEntityData.defineId(SkyGlider.class, EntityDataSerializers.INT);
    /** Chute d'un Planeur en l'air sans pilote. */
    private static final double UNRIDDEN_SINK = 0.15;

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private FlapStamina stamina;
    /** Charge du saut en attente (client du pilote). */
    private int pendingFlap = -1;

    public SkyGlider(EntityType<? extends SkyGlider> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder attributes() {
        return Animal.createMobAttributes().add(Attributes.MAX_HEALTH, 30).add(Attributes.MOVEMENT_SPEED, 0.25);
    }

    private FlapStamina stamina() {
        if (stamina == null) {
            stamina = new FlapStamina(FaunaConfig.read(MountConfig.MAX_FLAPS, 5),
                    FaunaConfig.read(MountConfig.FLAP_RECOVERY_TICKS, 60));
        }
        return stamina;
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new SitWhenOrderedToGoal(this));
        goalSelector.addGoal(2, new PanicGoal(this, 1.2));
        goalSelector.addGoal(3, new BreedGoal(this, 1.0));
        goalSelector.addGoal(4, new TemptGoal(this, 1.1, Ingredient.of(FaunaContent.SAP_TREAT.get()), false));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8f));
    }

    @Override
    public boolean isFood(ItemStack stack) {
        return stack.is(FaunaContent.SAP_TREAT.get());
    }

    @Override
    public boolean canMate(Animal other) {
        return isTame() && other instanceof SkyGlider g && g.isTame() && super.canMate(other);
    }

    @Nullable
    @Override
    public SkyGlider getBreedOffspring(ServerLevel level, AgeableMob other) {
        SkyGlider child = FaunaContent.SKY_GLIDER.get().create(level);
        if (child != null && getOwnerUUID() != null) {
            child.setOwnerUUID(getOwnerUUID());
            child.setTame(true);
        }
        return child;
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(SADDLED, false);
        entityData.define(FLAPS, 0);
    }

    // ---------------------------------------------------------------- apprivoisement, harnais, montée

    private boolean ownedBy(Player player) {
        return isTame() && player.getUUID().equals(getOwnerUUID());
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        boolean client = level().isClientSide;
        if (!isTame()) {
            if (!isFood(held) || isBaby()) {
                return InteractionResult.PASS;
            }
            if (!client) {
                consume(player, held);
                if (random.nextDouble() < FaunaConfig.read(MountConfig.TAME_CHANCE, 0.25)
                        && !ForgeEventFactory.onAnimalTame(this, player)) {
                    tame(player);
                    getNavigation().stop();
                    level().broadcastEntityEvent(this, (byte) 7);
                } else {
                    level().broadcastEntityEvent(this, (byte) 6);
                }
            }
            return InteractionResult.sidedSuccess(client);
        }
        if (!ownedBy(player)) {
            if (isSaddled() && held.isEmpty() && !client) {
                player.displayClientMessage(Texts.tr("mount.not_owner"), true);
            }
            return InteractionResult.PASS;
        }
        if (held.is(FaunaContent.GLIDER_HARNESS.get())) {
            if (!isSaddleable() || isSaddled() || GliderHarnessItem.isFilled(held)) {
                return InteractionResult.PASS;
            }
            if (!client) {
                equipSaddle(SoundSource.NEUTRAL);
                consume(player, held);
            }
            return InteractionResult.sidedSuccess(client);
        }
        if (isFood(held)) {
            if (getHealth() < getMaxHealth()) {
                if (!client) {
                    consume(player, held);
                    heal(8);
                }
                return InteractionResult.sidedSuccess(client);
            }
            return super.mobInteract(player, hand);
        }
        if (player.isSecondaryUseActive()) {
            if (!client) {
                boolean sit = !isOrderedToSit();
                setOrderedToSit(sit);
                setInSittingPose(sit);
                getNavigation().stop();
            }
            return InteractionResult.sidedSuccess(client);
        }
        if (isSaddled() && isOrderedToSit() && !isVehicle() && held.isEmpty()) {
            if (!client) {
                store(player, hand);
            }
            return InteractionResult.sidedSuccess(client);
        }
        if (isSaddled() && !isOrderedToSit() && !isVehicle()) {
            if (!client) {
                player.startRiding(this);
            }
            return InteractionResult.sidedSuccess(client);
        }
        return super.mobInteract(player, hand);
    }

    /** Assis et harnaché, il se range dans son harnais. */
    private void store(Player player, InteractionHand hand) {
        dropLeash(true, true);
        ItemStack harness = GliderHarnessItem.fill(this);
        discard();
        player.setItemInHand(hand, harness);
        level().playSound(null, player.blockPosition(), SoundEvents.HORSE_SADDLE, SoundSource.NEUTRAL, 0.8f, 0.8f);
        player.displayClientMessage(Texts.tr("mount.harness.stored"), true);
    }

    private static void consume(Player player, ItemStack held) {
        if (!player.getAbilities().instabuild) {
            held.shrink(1);
        }
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return getPassengers().isEmpty() && passenger instanceof Player p && ownedBy(p);
    }

    @Nullable
    @Override
    public LivingEntity getControllingPassenger() {
        return isSaddled() && getFirstPassenger() instanceof Player p && ownedBy(p) ? p : null;
    }

    @Override
    public double getPassengersRidingOffset() {
        return 1.2;
    }

    @Override
    public boolean isSaddleable() {
        return isAlive() && !isBaby() && isTame();
    }

    @Override
    public void equipSaddle(@Nullable SoundSource source) {
        entityData.set(SADDLED, true);
        if (source != null) {
            level().playSound(null, this, SoundEvents.HORSE_SADDLE, source, 0.8f, 1);
        }
    }

    @Override
    public boolean isSaddled() {
        return entityData.get(SADDLED);
    }

    @Override
    protected void dropEquipment() {
        super.dropEquipment();
        if (isSaddled()) {
            entityData.set(SADDLED, false);
            spawnAtLocation(FaunaContent.GLIDER_HARNESS.get());
        }
    }

    // ---------------------------------------------------------------- vol

    /** Battements restants (synchronisé). */
    public int flaps() {
        return entityData.get(FLAPS);
    }

    @Override
    public boolean canJump() {
        return isSaddled() && flaps() > 0;
    }

    @Override
    public void onPlayerJump(int power) {
        if (power >= 0 && canJump()) {
            pendingFlap = power;
        }
    }

    @Override
    public void handleStartJump(int power) {
        if (stamina().tryFlap()) {
            entityData.set(FLAPS, stamina().remaining());
            triggerAnim(FaunaAnimations.ACTION, "flap");
            playSound(SoundEvents.PHANTOM_FLAP, 1, 0.8f);
        }
    }

    @Override
    public void handleStopJump() {
    }

    @Override
    protected void tickRidden(Player player, Vec3 input) {
        super.tickRidden(player, input);
        setRot(player.getYRot(), player.getXRot() * 0.5f);
        yRotO = yBodyRot = yHeadRot = getYRot();
    }

    @Override
    protected Vec3 getRiddenInput(Player player, Vec3 input) {
        return new Vec3(player.xxa * 0.5, 0, player.zza > 0 ? player.zza : player.zza * 0.25);
    }

    @Override
    protected float getRiddenSpeed(Player player) {
        return (float) getAttributeValue(Attributes.MOVEMENT_SPEED);
    }

    @Override
    public void travel(Vec3 input) {
        LivingEntity rider = getControllingPassenger();
        if (rider == null || !isControlledByLocalInstance()) {
            super.travel(input);
            return;
        }
        if (pendingFlap >= 0) {
            Vec3 v = getDeltaMovement();
            setDeltaMovement(v.x, GliderPhysics.flapImpulse(pendingFlap), v.z);
            pendingFlap = -1;
            setOnGround(false);
            glide(rider);
            return;
        }
        if (onGround() || isInWater() || isInLava()) {
            super.travel(input);
            return;
        }
        glide(rider);
    }

    /** Avance dans la direction du regard ; la collision vanilla arrête le vol contre un mur. */
    private void glide(LivingEntity rider) {
        double speed = FaunaConfig.read(MountConfig.GLIDE_SPEED, 0.5);
        double vy = GliderPhysics.verticalSpeed(getDeltaMovement().y, rider.getXRot(), speed,
                FaunaConfig.read(MountConfig.SINK_RATE, 0.06));
        Vec3 ahead = Vec3.directionFromRotation(0, rider.getYRot()).scale(speed);
        setDeltaMovement(ahead.x, vy, ahead.z);
        move(MoverType.SELF, getDeltaMovement());
        calculateEntityAnimation(false);
    }

    @Override
    public void aiStep() {
        if (!level().isClientSide && !onGround() && !isInWater() && getControllingPassenger() == null
                && getDeltaMovement().y < -UNRIDDEN_SINK) {
            Vec3 v = getDeltaMovement();
            setDeltaMovement(v.x, -UNRIDDEN_SINK, v.z);
        }
        super.aiStep();
        if (level().isClientSide) {
            return;
        }
        if (onGround()) {
            stamina().tickOnGround();
        }
        if (flaps() != stamina().remaining()) {
            entityData.set(FLAPS, stamina().remaining());
        }
        // ni le Planeur ni son pilote ne se blessent en descendant
        getPassengers().forEach(Entity::resetFallDistance);
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    // ---------------------------------------------------------------- sauvegarde, animations

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Saddled", isSaddled());
        tag.putInt("Flaps", stamina().remaining());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(SADDLED, tag.getBoolean("Saddled"));
        if (tag.contains("Flaps")) {
            stamina().restore(tag.getInt("Flaps"));
        }
        entityData.set(FLAPS, stamina().remaining());
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        FaunaAnimations.register(controllers, this, moving -> isInSittingPose() ? "sit"
                : !onGround() ? "glide" : moving ? "walk" : "idle", "flap");
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
