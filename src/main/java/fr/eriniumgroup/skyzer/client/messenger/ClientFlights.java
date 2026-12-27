package fr.eriniumgroup.skyzer.client.messenger;

import fr.eriniumgroup.skyzer.client.sound.FollowingLoop;
import fr.eriniumgroup.skyzer.messenger.MessengerContent;
import fr.eriniumgroup.skyzer.messenger.flight.FlightMath;
import fr.eriniumgroup.skyzer.messenger.flight.Leg;
import fr.eriniumgroup.skyzer.messenger.flight.Waypoint;
import fr.eriniumgroup.skyzer.messenger.net.S2CFlightTracks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Trajectoires de Messagers connues du client (envoyées par le serveur aux joueurs proches) et horloge de
 * l'interpolation : temps de jeu du client décalé de l'écart relevé à la dernière réception.
 */
public final class ClientFlights {

    private static final Vector3f VIOLET = new Vector3f(0.659F, 0.333F, 0.969F); // #a855f7

    private static final Map<UUID, Leg> LEGS = new HashMap<>();
    /** Vols dont l'éclat de bascule inter-dimension est déjà passé (ou n'a pas lieu d'être). */
    private static final Set<UUID> FLASHED = new HashSet<>();
    private static final Map<UUID, FollowingLoop> HOVERS = new HashMap<>();
    /** Portée des hélices, en blocs (celle de {@code sounds.json}, plus de quoi monter en douceur). */
    private static final double HEARING = 28;
    private static long offset;
    private static boolean synced;

    private ClientFlights() {}

    public static void apply(S2CFlightTracks m) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) {
            offset = m.serverTick() - mc.level.getGameTime();
            synced = true;
        }
        for (UUID id : m.removed()) {
            LEGS.remove(id);
            FLASHED.remove(id);
        }
        for (S2CFlightTracks.Track t : m.added()) {
            Leg old = LEGS.put(t.flightId(), t.leg());
            boolean pastMid = m.serverTick() >= t.leg().startTick() + t.leg().durationTicks() / 2;
            if (old == null || !old.equals(t.leg())) {
                if (pastMid || !t.leg().interDim()) {
                    FLASHED.add(t.flightId());
                } else {
                    FLASHED.remove(t.flightId());
                }
            }
        }
    }

    public static void clear() {
        LEGS.clear();
        FLASHED.clear();
        HOVERS.clear();
        synced = false;
    }

    public static boolean isEmpty() {
        return LEGS.isEmpty() || !synced;
    }

    public static Map<UUID, Leg> legs() {
        return LEGS;
    }

    /** Temps de jeu du serveur estimé à cet instant, fractionnaire (interpolation entre deux ticks). */
    public static double now(ClientLevel level, float partialTick) {
        return level.getGameTime() + partialTick + offset;
    }

    /** Oublie les jambes terminées depuis plus de deux secondes et déclenche les éclats de bascule inter-dimension. */
    public static void tick(ClientLevel level) {
        if (isEmpty()) {
            return;
        }
        double now = now(level, 0F);
        String dim = level.dimension().location().toString();
        var it = LEGS.entrySet().iterator();
        while (it.hasNext()) {
            var e = it.next();
            Leg leg = e.getValue();
            if (now > leg.endTick() + 40) {
                FLASHED.remove(e.getKey());
                HOVERS.remove(e.getKey());
                it.remove();
                continue;
            }
            FollowingLoop loop = FollowingLoop.keep(HOVERS.get(e.getKey()), MessengerContent.HOVER.get(), SoundSource.NEUTRAL, () -> hover(e.getKey()));
            if (loop != null) {
                HOVERS.put(e.getKey(), loop);
            }
            if (leg.interDim() && !FLASHED.contains(e.getKey()) && now >= leg.startTick() + leg.durationTicks() / 2.0) {
                FLASHED.add(e.getKey());
                flash(level, dim, leg);
            }
        }
    }

    /** Où est ce Messager pour l'oreille ; {@code null} s'il est posé, trop loin ou dans une autre dimension. */
    private static FollowingLoop.Now hover(UUID id) {
        Minecraft mc = Minecraft.getInstance();
        Leg leg = LEGS.get(id);
        if (leg == null || mc.level == null || mc.player == null) {
            return null;
        }
        double now = now(mc.level, 0F);
        Waypoint w = FlightMath.position(leg, now);
        Vec3 at = new Vec3(w.x(), w.y() + ARC * Math.sin(Math.PI * FlightMath.progress(leg, now)), w.z());
        boolean heard = now >= leg.startTick() && now <= leg.endTick() && w.dim().equals(mc.level.dimension().location().toString())
                && mc.player.position().distanceToSqr(at) < HEARING * HEARING;
        return heard ? new FollowingLoop.Now(at, 1F, 0.95F + (id.hashCode() & 15) / 150F) : null;
    }

    /** Gerbe violette : disparition côté départ, réapparition côté arrivée (chacune seulement si le joueur y est). */
    private static void flash(ClientLevel level, String dim, Leg leg) {
        double half = leg.startTick() + leg.durationTicks() / 2.0;
        double eps = 0.001;
        if (dim.equals(leg.from().dim())) {
            burst(level, FlightMath.position(leg, half - eps), leg, half);
        }
        if (dim.equals(leg.to().dim())) {
            burst(level, FlightMath.position(leg, half + eps), leg, half);
        }
    }

    private static void burst(ClientLevel level, Waypoint w, Leg leg, double at) {
        RandomSource r = level.getRandom();
        double y = w.y() + ARC * Math.sin(Math.PI * FlightMath.progress(leg, at));
        // Dense et large : il se lit à plus de 30 blocs, là où le Messager est au sommet de son arc.
        for (int i = 0; i < 160; i++) {
            level.addParticle(new DustParticleOptions(VIOLET, 4.0F), true,
                    w.x() + r.nextGaussian() * 1.2, y + 0.5 + r.nextGaussian() * 1.2, w.z() + r.nextGaussian() * 1.2,
                    r.nextGaussian() * 0.08, r.nextGaussian() * 0.08, r.nextGaussian() * 0.08);
        }
    }

    /** Amplitude de l'arc vertical cosmétique, en blocs. */
    public static final double ARC = 24.0;
}
