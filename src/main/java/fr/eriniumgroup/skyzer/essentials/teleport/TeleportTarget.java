package fr.eriniumgroup.skyzer.essentials.teleport;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public record TeleportTarget(ResourceKey<Level> dim, Vec3 pos, float yaw, float pitch) {

    public static TeleportTarget of(ServerPlayer p) {
        return new TeleportTarget(p.level().dimension(), p.position(), p.getYRot(), p.getXRot());
    }
}
