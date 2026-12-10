package fr.eriniumgroup.skyzer.mixin;

import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Remet à zéro le compteur « en vol » : le propulseur ne doit pas faire expulser le joueur. */
@Mixin(ServerGamePacketListenerImpl.class)
public interface FloatingAccessor {

    @Accessor("aboveGroundTickCount")
    void skyzer$setAboveGroundTickCount(int ticks);
}
