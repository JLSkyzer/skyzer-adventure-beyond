package fr.eriniumgroup.skyzer.client.warehouse;

import fr.eriniumgroup.skyzer.warehouse.net.S2CPorters;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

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

    /** Robot visé, s'il est devant tout le reste. */
    @javax.annotation.Nullable
    static UUID aimed(Minecraft mc) {
        if (mc.player == null || mc.level == null || mc.gameMode == null || TRACKS.isEmpty()) {
            return null;
        }
        Vec3 eye = mc.player.getEyePosition();
        double best = Math.min(mc.gameMode.getPickRange(), mc.hitResult == null || mc.hitResult.getType() == HitResult.Type.MISS ? 99 : mc.hitResult.getLocation().distanceTo(eye));
        Vec3 end = eye.add(mc.player.getViewVector(1).scale(best));
        double now = now(mc.level, 0);
        UUID found = null;
        for (S2CPorters.Track t : TRACKS.values()) {
            var p = t.motion().at(now);
            var hit = new AABB(p.x() - 0.45, p.y(), p.z() - 0.45, p.x() + 0.45, p.y() + 1.05, p.z() + 0.45).clip(eye, end);
            if (hit.isPresent() && hit.get().distanceTo(eye) < best) {
                best = hit.get().distanceTo(eye);
                found = t.id();
            }
        }
        return found;
    }

    static void tick(ClientLevel level) {
        PorterSounds.tick(level, TRACKS, level.getGameTime() + offset);
    }
}
