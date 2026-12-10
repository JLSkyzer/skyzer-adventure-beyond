package fr.eriniumgroup.skyzer.world.guardian;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractHurtingProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

/** Trait d'un Gardien : ne blesse que les joueurs, ne se renvoie pas, disparaît en cinq secondes. */
public class StarBolt extends AbstractHurtingProjectile implements GeoEntity {

    private static final double SPEED = 0.9;
    private static final int LIFETIME = 100;

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private float damage;

    public StarBolt(EntityType<? extends StarBolt> type, Level level) {
        super(type, level);
    }

    public StarBolt(Level level, LivingEntity owner, Vec3 from, Vec3 direction, float damage) {
        super(GuardianContent.STAR_BOLT.get(), level);
        setOwner(owner);
        moveTo(from.x, from.y, from.z, getYRot(), getXRot());
        // l'accélération du projectile vanilla tend vers pouvoir / (1 - inertie), inertie 0,95
        xPower = direction.x * SPEED * 0.05;
        yPower = direction.y * SPEED * 0.05;
        zPower = direction.z * SPEED * 0.05;
        setDeltaMovement(direction.scale(SPEED));
        this.damage = damage;
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && tickCount > LIFETIME) {
            discard();
        }
    }

    @Override
    protected boolean shouldBurn() {
        return false;
    }

    @Override
    protected ParticleOptions getTrailParticle() {
        return ParticleTypes.END_ROD;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        super.onHitEntity(hit);
        if (!level().isClientSide && hit.getEntity() instanceof ServerPlayer p) {
            p.hurt(damageSources().mobProjectile(this, getOwner() instanceof LivingEntity o ? o : null), damage);
            discard();
        }
    }

    @Override
    protected void onHitBlock(BlockHitResult hit) {
        super.onHitBlock(hit);
        if (!level().isClientSide) {
            discard();
        }
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
