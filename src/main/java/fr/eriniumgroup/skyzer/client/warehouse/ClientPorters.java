package fr.eriniumgroup.skyzer.client.warehouse;

import fr.eriniumgroup.skyzer.warehouse.net.S2CPorters;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Robots connus du client et horloge de leurs mouvements : l'heure du serveur, relevée à chaque envoi. */
public final class ClientPorters {

    private static final Map<UUID, S2CPorters.Track> TRACKS = new HashMap<>();
    private static long offset;

    private ClientPorters() {}

    public static void apply(S2CPorters m) {
        var level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        offset = m.serverTick() - level.getGameTime();
        m.removed().forEach(TRACKS::remove);
        m.tracks().forEach(t -> TRACKS.put(t.id(), t));
    }

    public static void clear() {
        TRACKS.clear();
        PorterSounds.clear();
    }

    public static Map<UUID, S2CPorters.Track> tracks() {
        return TRACKS;
    }

    public static double now(ClientLevel level, float partialTick) {
        return level.getGameTime() + partialTick + offset;
    }

    static void tick(ClientLevel level) {
        PorterSounds.tick(level, TRACKS, level.getGameTime() + offset);
    }
}
