package fr.eriniumgroup.skyzer.space.event;

import fr.eriniumgroup.skyzer.space.SpaceContent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

/** Météore en chute. Jamais sauvegardé : un chunk qui se décharge l'emporte, sans cratère différé. */
public class FusioniteMeteor extends Entity {

    private static final int HEIGHT = 80;
    private static final double SPEED = 1.2;

    public FusioniteMeteor(EntityType<? extends FusioniteMeteor> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    public static void spawn(ServerLevel level, BlockPos target, RandomSource random) {
        FusioniteMeteor meteor = SpaceContent.METEOR.get().create(level);
        if (meteor == null) {
            return;
        }
        int y = Math.min(level.getMaxBuildHeight() - 1, target.getY() + HEIGHT);
        meteor.setPos(target.getX() + 0.5, y, target.getZ() + 0.5);
        meteor.setDeltaMovement(0, -SPEED, 0);
        level.addFreshEntity(meteor);
    }

    @Override
    public void tick() {
        super.tick();
        Vec3 motion = getDeltaMovement();
        Vec3 next = position().add(motion);
        if (level().isClientSide) {
            level().addParticle(ParticleTypes.FLAME, getX(), getY() + 0.6, getZ(), 0, 0.05, 0);
            level().addParticle(ParticleTypes.SOUL_FIRE_FLAME, getX(), getY() + 1.1, getZ(), 0, 0.05, 0);
            setPos(next);
            return;
        }
        ServerLevel level = (ServerLevel) level();
        BlockPos below = BlockPos.containing(next);
        if (tickCount > 200 || next.y <= level.getMinBuildHeight() || !level.hasChunkAt(below)) {
            discard();
            return;
        }
        for (LivingEntity hit : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().expandTowards(motion))) {
            hit.hurt(damageSources().fallingBlock(this), 4f);
        }
        if (!level.getBlockState(below).getCollisionShape(level, below).isEmpty()) {
            MeteorImpact.impact(level, below, level.random);
            discard();
            return;
        }
        setPos(next);
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    protected void defineSynchedData() {
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
