package fr.eriniumgroup.skyzer.client.warehouse;

import fr.eriniumgroup.skyzer.warehouse.net.S2CPorters;
import fr.eriniumgroup.skyzer.warehouse.porter.Ease;
import fr.eriniumgroup.skyzer.warehouse.porter.Motion;
import fr.eriniumgroup.skyzer.warehouse.porter.Pose;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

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
    }

    public static Map<UUID, S2CPorters.Track> tracks() {
        return TRACKS;
    }

    public static double now(ClientLevel level, float partialTick) {
        return level.getGameTime() + partialTick + offset;
    }

    /** Bruits du robot, joués au moment où l'image clé passe. */
    static void tick(ClientLevel level) {
        if (TRACKS.isEmpty()) {
            return;
        }
        long now = level.getGameTime() + offset;
        for (S2CPorters.Track t : TRACKS.values()) {
            Motion m = t.motion();
            long at = now - m.start();
            if (at < 0 || now > m.end()) {
                continue;
            }
            for (int i = 1; i < m.frames().size(); i++) {
                Motion.Frame a = m.frames().get(i - 1), b = m.frames().get(i);
                if (at == a.tick()) {
                    starts(level, a.pose(), b, t);
                }
                if (b.ease() == Ease.ROLL && at > a.tick() && at < b.tick() && (at - a.tick()) % 5 == 0) {
                    play(level, m.at(now), SoundEvents.CHAIN_STEP, 0.16F, 1.5F);
                }
            }
        }
    }

    private static void starts(ClientLevel level, Pose from, Motion.Frame to, S2CPorters.Track t) {
        Pose p = to.pose();
        if (p.arm() != from.arm()) {
            if (from.arm() == 1) {
                play(level, from, t.taken().isEmpty() ? SoundEvents.ITEM_FRAME_ADD_ITEM : SoundEvents.ITEM_FRAME_REMOVE_ITEM, 0.7F, 1F);
            }
            play(level, from, p.arm() > from.arm() ? SoundEvents.PISTON_EXTEND : SoundEvents.PISTON_CONTRACT, 0.12F, 1.9F);
        } else if (p.mast() != from.mast()) {
            play(level, from, SoundEvents.PISTON_EXTEND, 0.1F, p.mast() > from.mast() ? 0.7F : 0.55F);
        }
    }

    private static void play(ClientLevel level, Pose at, SoundEvent s, float volume, float pitch) {
        level.playLocalSound(at.x(), at.y() + at.mast() + 0.5, at.z(), s, SoundSource.BLOCKS, volume, pitch, false);
    }
}
