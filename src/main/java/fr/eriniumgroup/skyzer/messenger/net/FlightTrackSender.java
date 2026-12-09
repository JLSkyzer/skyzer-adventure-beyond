package fr.eriniumgroup.skyzer.messenger.net;

import fr.eriniumgroup.skyzer.messenger.MessengerService;
import fr.eriniumgroup.skyzer.messenger.flight.FlightSettings;
import fr.eriniumgroup.skyzer.messenger.flight.Leg;
import fr.eriniumgroup.skyzer.messenger.flight.TrackGeometry;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Envoie à chaque joueur, toutes les 40 ticks, la <b>différence</b> des jambes de vol qui passent près de lui dans sa
 * dimension. L'ensemble déjà envoyé est mémorisé par joueur (oublié à la déconnexion). Un vol en file ou en attente de
 * retrait n'est pas en l'air : il n'apparaît jamais ici.
 */
public final class FlightTrackSender {

    /** Ce que chaque joueur connaît déjà : vol, jambe. */
    private static final Map<UUID, Map<UUID, Leg>> SENT = new HashMap<>();

    private FlightTrackSender() {}

    public static void tick(MinecraftServer server) {
        if (server.getPlayerList().getPlayers().isEmpty()) {
            SENT.clear();
            return;
        }
        long now = server.overworld().getGameTime();
        double radius = FlightSettings.fromConfig().trackRadius();
        Map<UUID, Leg> air = MessengerService.get(server).airLegs();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            S2CFlightTracks m = diffFor(p, air, radius, now);
            if (m != null) {
                MessengerNet.PACKETS.send(p, m);
            }
        }
    }

    /**
     * Calcule (et mémorise comme envoyée) la différence pour ce joueur ; {@code null} si rien n'a changé. Séparé de
     * l'envoi pour être testable sans canal réseau.
     */
    @Nullable
    public static S2CFlightTracks diffFor(ServerPlayer p, Map<UUID, Leg> air, double radius, long now) {
        String dim = p.level().dimension().location().toString();
        Map<UUID, Leg> known = SENT.computeIfAbsent(p.getUUID(), k -> new HashMap<>());
        List<S2CFlightTracks.Track> added = new ArrayList<>();
        List<UUID> removed = new ArrayList<>();
        Map<UUID, Leg> near = new HashMap<>();
        for (Map.Entry<UUID, Leg> e : air.entrySet()) {
            if (TrackGeometry.near(e.getValue(), dim, p.getX(), p.getY(), p.getZ(), radius)) {
                near.put(e.getKey(), e.getValue());
            }
        }
        for (Map.Entry<UUID, Leg> e : near.entrySet()) {
            if (!e.getValue().equals(known.get(e.getKey()))) {
                added.add(new S2CFlightTracks.Track(e.getKey(), e.getValue()));
            }
        }
        for (UUID id : known.keySet()) {
            if (!near.containsKey(id)) {
                removed.add(id);
            }
        }
        if (added.isEmpty() && removed.isEmpty()) {
            return null;
        }
        known.clear();
        known.putAll(near);
        return new S2CFlightTracks(now, added, removed);
    }

    public static void forget(UUID player) {
        SENT.remove(player);
    }

    /** Pour les tests : oublie tout ce qui a été envoyé. */
    public static void resetForTests() {
        SENT.clear();
    }
}
