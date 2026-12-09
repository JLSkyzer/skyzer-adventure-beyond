package fr.eriniumgroup.skyzer.essentials.warp;

import fr.eriniumgroup.skyzer.core.persistence.SkyzerData;
import fr.eriniumgroup.skyzer.essentials.teleport.TeleportTarget;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Point de /spawn : celui de /setspawn, sinon le spawn partagé de l'Overworld. */
public final class SpawnPoint extends SavedData {

    @Nullable private TeleportTarget target;

    public static SpawnPoint data(MinecraftServer server) {
        return SkyzerData.get(server, "essentials_spawn", SpawnPoint::load, SpawnPoint::new);
    }

    public static TeleportTarget get(MinecraftServer server) {
        SpawnPoint d = data(server);
        if (d.target != null) {
            return d.target;
        }
        ServerLevel o = server.overworld();
        var p = o.getSharedSpawnPos();
        return new TeleportTarget(o.dimension(), new Vec3(p.getX() + 0.5, p.getY(), p.getZ() + 0.5), o.getSharedSpawnAngle(), 0);
    }

    public void set(TeleportTarget t) {
        this.target = t;
        setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        if (target != null) {
            TeleportTarget.CODEC.encodeStart(NbtOps.INSTANCE, target).result().ifPresent(t -> tag.put("spawn", t));
        }
        return tag;
    }

    public static SpawnPoint load(CompoundTag tag) {
        SpawnPoint s = new SpawnPoint();
        if (tag.contains("spawn")) {
            s.target = TeleportTarget.CODEC.parse(NbtOps.INSTANCE, tag.get("spawn")).result().orElse(null);
        }
        return s;
    }
}
