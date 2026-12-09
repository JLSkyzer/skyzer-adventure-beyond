package fr.eriniumgroup.skyzer.essentials.teleport;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public record TeleportTarget(ResourceKey<Level> dim, Vec3 pos, float yaw, float pitch) {

    public static final com.mojang.serialization.Codec<TeleportTarget> CODEC = com.mojang.serialization.codecs.RecordCodecBuilder.create(i -> i.group(
            Level.RESOURCE_KEY_CODEC.fieldOf("dim").forGetter(TeleportTarget::dim),
            Vec3.CODEC.fieldOf("pos").forGetter(TeleportTarget::pos),
            com.mojang.serialization.Codec.FLOAT.fieldOf("yaw").forGetter(TeleportTarget::yaw),
            com.mojang.serialization.Codec.FLOAT.fieldOf("pitch").forGetter(TeleportTarget::pitch)).apply(i, TeleportTarget::new));

    public static TeleportTarget of(ServerPlayer p) {
        return new TeleportTarget(p.level().dimension(), p.position(), p.getYRot(), p.getXRot());
    }
}
