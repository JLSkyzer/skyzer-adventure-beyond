package fr.eriniumgroup.skyzer.warehouse.porter;

import fr.eriniumgroup.skyzer.warehouse.WarehouseContent;
import fr.eriniumgroup.skyzer.warehouse.WarehouseService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.vehicle.DismountHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;

/**
 * La place d'un joueur sur un Porteur (S6.1). Le robot n'est pas une entité : ce siège le suit, invisible, sans collision, et
 * n'est jamais enregistré. Chez le joueur il lit le même mouvement que le dessin du robot, donc il ne tremble pas.
 */
public final class SeatEntity extends Entity {

    private static final EntityDataAccessor<Optional<UUID>> PORTER = SynchedEntityData.defineId(SeatEntity.class, EntityDataSerializers.OPTIONAL_UUID);
    /** Hauteur et recul de la place, sur le plateau arrière. */
    private static final double HEIGHT = 0.42, BACK = 0.3;

    /** Posture du robot au tick qui vient, chez le joueur. */
    private static volatile Function<UUID, Pose> view = id -> null;

    /** Dernier lacet suivi : le joueur tourne avec le robot. */
    private float turned = Float.NaN;

    public SeatEntity(EntityType<? extends SeatEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    public static SeatEntity on(ServerLevel level, UUID porter, Pose at) {
        SeatEntity s = new SeatEntity(WarehouseContent.SEAT.get(), level);
        s.entityData.set(PORTER, Optional.of(porter));
        s.follow(at);
        s.setOldPosAndRot();
        return s;
    }

    public static void setView(Function<UUID, Pose> v) {
        view = v;
    }

    @Nullable
    public UUID porter() {
        return entityData.get(PORTER).orElse(null);
    }

    @Override
    public void tick() {
        super.tick();
        UUID id = porter();
        if (level().isClientSide) {
            Pose p = id == null ? null : view.apply(id);
            if (p != null) {
                follow(p);
            }
            return;
        }
        Pose p = id == null || !isVehicle() ? null : WarehouseService.get(((ServerLevel) level()).getServer()).pose(id, level().dimension());
        if (p == null) {
            ejectPassengers(); // tant que le siège existe : la descente cherche une place libre
            discard();
        } else {
            follow(p);
        }
    }

    private void follow(Pose p) {
        double a = Math.toRadians(p.yaw());
        setPos(p.x() + Math.sin(a) * BACK, p.y() + HEIGHT, p.z() - Math.cos(a) * BACK);
        float by = Float.isNaN(turned) ? 0 : Pose.turnBetween(turned, p.yaw());
        turned = p.yaw();
        setYRot(p.yaw());
        if (by != 0 && level().isClientSide) {
            for (Entity e : getPassengers()) {
                e.setYRot(e.getYRot() + by);
                e.setYHeadRot(e.getYHeadRot() + by);
            }
        }
    }

    /** Les positions du serveur ne servent que si le mouvement du robot est inconnu ici. */
    @Override
    public void lerpTo(double x, double y, double z, float yaw, float pitch, int steps, boolean teleport) {
        if (porter() == null || view.apply(porter()) == null) {
            super.lerpTo(x, y, z, yaw, pitch, steps, teleport);
        }
    }

    @Override
    public double getPassengersRidingOffset() {
        return 0.1;
    }

    /** À côté du rail si possible, sinon dessus : jamais dans un bloc. */
    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity who) {
        BlockPos here = BlockPos.containing(getX(), getY(), getZ());
        Direction back = Direction.fromYRot(getYRot()).getOpposite();
        for (Direction d : new Direction[] {back.getClockWise(), back.getCounterClockWise(), back, back.getOpposite(), null}) {
            for (int dy : new int[] {0, -1, 1}) {
                BlockPos to = (d == null ? here : here.relative(d)).above(dy);
                Vec3 free = DismountHelper.findSafeDismountLocation(who.getType(), level(), to, false);
                if (free != null) {
                    return free;
                }
            }
        }
        return super.getDismountLocationForPassenger(who);
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(PORTER, Optional.empty());
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
