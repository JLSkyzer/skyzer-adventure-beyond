package fr.eriniumgroup.skyzer.messenger.net;

import fr.eriniumgroup.skyzer.messenger.flight.Leg;
import fr.eriniumgroup.skyzer.messenger.flight.LegKind;
import fr.eriniumgroup.skyzer.messenger.flight.Waypoint;
import net.minecraft.network.FriendlyByteBuf;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Serveur vers client : différence des trajectoires de Messagers proches (jambes ajoutées ou remplacées, vols
 * disparus). Le client interpole la position ; aucune entité n'existe (décision 1 du plan M4).
 *
 * @param serverTick temps de jeu du serveur à l'envoi (cale l'horloge du client)
 */
public record S2CFlightTracks(long serverTick, List<Track> added, List<UUID> removed) {

    private static final int MAX = 4096;

    public record Track(UUID flightId, Leg leg) {}

    public static void encode(S2CFlightTracks m, FriendlyByteBuf buf) {
        buf.writeLong(m.serverTick);
        buf.writeVarInt(m.added.size());
        for (Track t : m.added) {
            buf.writeUUID(t.flightId);
            writeLeg(buf, t.leg);
        }
        buf.writeVarInt(m.removed.size());
        m.removed.forEach(buf::writeUUID);
    }

    public static S2CFlightTracks decode(FriendlyByteBuf buf) {
        long tick = buf.readLong();
        int n = Math.min(buf.readVarInt(), MAX);
        List<Track> added = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            added.add(new Track(buf.readUUID(), readLeg(buf)));
        }
        int r = Math.min(buf.readVarInt(), MAX);
        List<UUID> removed = new ArrayList<>(r);
        for (int i = 0; i < r; i++) {
            removed.add(buf.readUUID());
        }
        return new S2CFlightTracks(tick, added, removed);
    }

    private static void writeWaypoint(FriendlyByteBuf buf, Waypoint w) {
        buf.writeUtf(w.dim(), 128);
        buf.writeDouble(w.x());
        buf.writeDouble(w.y());
        buf.writeDouble(w.z());
    }

    private static Waypoint readWaypoint(FriendlyByteBuf buf) {
        return new Waypoint(buf.readUtf(128), buf.readDouble(), buf.readDouble(), buf.readDouble());
    }

    private static void writeLeg(FriendlyByteBuf buf, Leg l) {
        buf.writeEnum(l.kind());
        writeWaypoint(buf, l.from());
        writeWaypoint(buf, l.to());
        buf.writeDouble(l.fromScale());
        buf.writeDouble(l.toScale());
        buf.writeLong(l.startTick());
        buf.writeLong(l.durationTicks());
        buf.writeDouble(l.distance());
    }

    private static Leg readLeg(FriendlyByteBuf buf) {
        LegKind kind = buf.readEnum(LegKind.class);
        Waypoint from = readWaypoint(buf);
        Waypoint to = readWaypoint(buf);
        return new Leg(kind, from, to, buf.readDouble(), buf.readDouble(), buf.readLong(), buf.readLong(), buf.readDouble());
    }
}
