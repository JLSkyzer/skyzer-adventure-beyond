package fr.eriniumgroup.skyzer.world.sentinel;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Sentinelle gardienne : mêlée, son bouclier arrête la moitié des projectiles venus de face. */
public final class SentinelWarden extends SentinelBase {

    public SentinelWarden(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder attributes() {
        return createAttributes().add(Attributes.MAX_HEALTH, 40).add(Attributes.ARMOR, 8)
                .add(Attributes.ATTACK_DAMAGE, 7).add(Attributes.MOVEMENT_SPEED, 0.24).add(Attributes.FOLLOW_RANGE, 32);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!level().isClientSide && !isNoAi() && source.getDirectEntity() instanceof Projectile p) {
            Vec3 to = p.position().subtract(position()).multiply(1, 0, 1).normalize();
            Vec3 look = Vec3.directionFromRotation(0, yBodyRot);
            if (look.dot(to) > 0.3 && random.nextBoolean()) {
                playSound(SoundEvents.SHIELD_BLOCK, 1.0F, 1.0F);
                return false;
            }
        }
        return super.hurt(source, amount);
    }
}
