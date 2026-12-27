package fr.eriniumgroup.skyzer.client.warehouse;

import fr.eriniumgroup.skyzer.client.sound.FollowingLoop;
import fr.eriniumgroup.skyzer.warehouse.WarehouseSounds;
import fr.eriniumgroup.skyzer.warehouse.net.S2CPorters;
import fr.eriniumgroup.skyzer.warehouse.porter.Motion;
import fr.eriniumgroup.skyzer.warehouse.porter.Pose;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Bruits d'un robot, déduits de son mouvement : ce qu'on entend est toujours ce qu'on voit. */
final class PorterSounds {

    /** Au-delà, rien ne s'entend : inutile d'occuper un canal de son. */
    private static final double HEARING = 20;
    /** Un salut par passage, pas à chaque aller-retour. */
    private static final int GREET_EVERY = 600;
    /** Durée du bruit de monte-charge : il se répète tant que le robot monte. */
    private static final int HOIST = 40;

    private static final Map<UUID, PorterSounds> ALL = new HashMap<>();

    private Pose pose;
    private double roll, lift, turn;
    private long greetedAt = Long.MIN_VALUE / 2, hoistedAt = greetedAt;
    /** Sens du dernier geste du bras : 1 il se tend, -1 il se replie, 0 replié. */
    private int reach;
    private boolean slow, audible;
    private FollowingLoop rollLoop, motorLoop;

    private PorterSounds(Pose pose) {
        this.pose = pose;
    }

    static void clear() {
        ALL.values().forEach(s -> s.audible = false);
        ALL.clear();
    }

    static void tick(ClientLevel level, Map<UUID, S2CPorters.Track> tracks, long now) {
        ALL.entrySet().removeIf(e -> {
            boolean gone = !tracks.containsKey(e.getKey());
            e.getValue().audible &= !gone;
            return gone;
        });
        tracks.forEach((id, t) -> ALL.computeIfAbsent(id, k -> new PorterSounds(t.motion().at(now))).step(level, t, now));
    }

    private void step(ClientLevel level, S2CPorters.Track t, long now) {
        Motion m = t.motion();
        Pose from = pose, to = m.at(now);
        pose = to;
        slow = t.slow();
        roll = Math.abs(to.x() - from.x()) + Math.abs(to.z() - from.z());
        double rise = roll < 1e-4 ? to.y() - from.y() : 0; // dans un monte-charge
        lift = to.mast() - from.mast() + rise;
        turn = Math.abs(Pose.turnBetween(from.yaw(), to.yaw())) + Math.abs(Pose.turnBetween(from.armYaw(), to.armYaw()));
        var player = Minecraft.getInstance().player;
        // un grand saut est un rattrapage après une coupure, pas un déplacement
        audible = player != null && roll < 2 && Math.min(player.position().distanceTo(head(to)), player.position().distanceTo(feet(to))) < HEARING;
        if (!audible) {
            return;
        }
        rollLoop = FollowingLoop.keep(rollLoop, WarehouseSounds.ROLL.get(), SoundSource.BLOCKS, this::rolling);
        motorLoop = FollowingLoop.keep(motorLoop, WarehouseSounds.MOTOR.get(), SoundSource.BLOCKS, this::motor);
        if (Mth.floor(from.x()) != Mth.floor(to.x()) || Mth.floor(from.z()) != Mth.floor(to.z())) {
            play(level, feet(to), WarehouseSounds.JOINT.get());
        }
        if (rise != 0 && now - hoistedAt > HOIST) {
            hoistedAt = now;
            play(level, feet(to), WarehouseSounds.LIFT.get());
        }
        if (Mth.floor(from.mast()) != Mth.floor(to.mast())) {
            play(level, head(to), WarehouseSounds.NOTCH.get());
        }
        // un geste commence quand le bras change de sens : un trajet reçu en retard ne le fait pas manquer
        int way = Float.compare(to.arm(), from.arm());
        if (way != 0 && way != reach) {
            arm(level, way > 0, head(to), t);
        }
        reach = way != 0 ? way : to.arm() == 0 ? 0 : reach;
        if (roll > 0 && player.position().distanceToSqr(feet(to)) < 9 && now - greetedAt > GREET_EVERY) {
            greetedAt = now;
            play(level, head(to), WarehouseSounds.GREET.get());
        }
    }

    private void arm(ClientLevel level, boolean out, Vec3 at, S2CPorters.Track t) {
        if (out) {
            play(level, at, WarehouseSounds.ARM_OUT.get());
        } else {
            play(level, at, (t.taken().isEmpty() ? WarehouseSounds.DROP : WarehouseSounds.GRAB).get());
            play(level, at, WarehouseSounds.ARM_IN.get());
        }
    }

    private FollowingLoop.Now rolling() {
        float v = (float) Math.min(1, roll * 20 / Motion.SPEED);
        return audible ? new FollowingLoop.Now(feet(pose), Mth.sqrt(v), (slow ? 0.75F : 0.85F) + 0.25F * v) : null;
    }

    /** Le même moteur lève le mât et tourne la tête : plus aigu en montant, plus grave en descendant. */
    private FollowingLoop.Now motor() {
        float up = (float) Math.min(1, Math.abs(lift) * 8), side = (float) Math.min(1, turn / 9);
        float pitch = lift > 0 ? 1F + 0.35F * up : lift < 0 ? 0.95F - 0.2F * up : 0.8F + 0.1F * side;
        return audible ? new FollowingLoop.Now(lift != 0 ? head(pose) : feet(pose), Math.max(up, side * 0.7F), slow ? pitch * 0.85F : pitch) : null;
    }

    private static Vec3 feet(Pose p) {
        return new Vec3(p.x(), p.y() + 0.3, p.z());
    }

    private static Vec3 head(Pose p) {
        return new Vec3(p.x(), p.y() + p.mast() + 0.5, p.z());
    }

    private static void play(ClientLevel level, Vec3 at, SoundEvent s) {
        level.playLocalSound(at.x, at.y, at.z, s, SoundSource.BLOCKS, 1F, 0.95F + level.random.nextFloat() * 0.1F, false);
    }
}
