package fr.eriniumgroup.skyzer.mixin;

import net.minecraft.network.Connection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Queue;

/** Paquets en attente d'une connexion : à vider quand un personnage reste après le départ de son joueur. */
@Mixin(Connection.class)
public interface ConnectionQueueAccessor {

    @Accessor("queue")
    Queue<?> skyzer$queue();
}
