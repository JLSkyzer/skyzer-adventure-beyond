package fr.eriniumgroup.skyzer.core.progress;

import net.minecraft.server.MinecraftServer;

import java.util.UUID;
import java.util.function.BiFunction;

/** Acte courant d'un joueur (1 à 3) ; la source est posée par M7 (Chroniques). Sans source : Acte 1. */
public final class ActProvider {

    private static volatile BiFunction<MinecraftServer, UUID, Integer> source;

    private ActProvider() {}

    public static void setSource(BiFunction<MinecraftServer, UUID, Integer> s) {
        source = s;
    }

    public static int currentAct(MinecraftServer server, UUID player) {
        BiFunction<MinecraftServer, UUID, Integer> s = source;
        if (s == null) {
            return 1;
        }
        Integer act = s.apply(server, player);
        return act == null ? 1 : Math.max(1, Math.min(3, act));
    }
}
