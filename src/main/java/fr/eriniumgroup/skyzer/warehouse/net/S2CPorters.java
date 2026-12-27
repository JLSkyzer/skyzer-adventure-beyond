package fr.eriniumgroup.skyzer.warehouse.net;

import fr.eriniumgroup.skyzer.warehouse.porter.Ease;
import fr.eriniumgroup.skyzer.warehouse.porter.Motion;
import fr.eriniumgroup.skyzer.warehouse.porter.Pose;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Robots proches : leur mouvement entier est donné d'avance, le client n'a plus qu'à le dérouler. */
public record S2CPorters(long serverTick, List<Track> tracks, List<UUID> removed) {

    private static final int MAX = 1024, MAX_FRAMES = 4096;

    /**
     * @param taken objet que le bras vient de prendre, visible tant qu'il se replie
     * @param given objet qu'il va poser, visible une fois devant le bloc
     * @param cargo quelques piles de la soute, visibles sur son dos
     */
    public record Track(UUID id, Motion motion, boolean slow, ItemStack taken, ItemStack given, List<ItemStack> cargo) {}

    public static void encode(S2CPorters m, FriendlyByteBuf buf) {
        buf.writeLong(m.serverTick);
        buf.writeVarInt(m.tracks.size());
        for (Track t : m.tracks) {
            buf.writeUUID(t.id);
            buf.writeLong(t.motion.start());
            buf.writeVarInt(t.motion.frames().size());
            for (Motion.Frame f : t.motion.frames()) {
                buf.writeVarInt(f.tick());
                buf.writeEnum(f.ease());
                Pose p = f.pose();
                buf.writeDouble(p.x());
                buf.writeDouble(p.y());
                buf.writeDouble(p.z());
                buf.writeFloat(p.yaw());
                buf.writeFloat(p.mast());
                buf.writeFloat(p.armYaw());
                buf.writeFloat(p.arm());
                buf.writeCollection(f.rise(), FriendlyByteBuf::writeVarInt);
            }
            buf.writeBoolean(t.slow);
            buf.writeItem(t.taken);
            buf.writeItem(t.given);
            buf.writeCollection(t.cargo, FriendlyByteBuf::writeItem);
        }
        buf.writeCollection(m.removed, FriendlyByteBuf::writeUUID);
    }

    public static S2CPorters decode(FriendlyByteBuf buf) {
        long tick = buf.readLong();
        int n = Math.min(buf.readVarInt(), MAX);
        List<Track> tracks = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            UUID id = buf.readUUID();
            long start = buf.readLong();
            int k = Math.min(buf.readVarInt(), MAX_FRAMES);
            List<Motion.Frame> frames = new ArrayList<>(k);
            for (int j = 0; j < k; j++) {
                int at = buf.readVarInt();
                Ease ease = buf.readEnum(Ease.class);
                frames.add(new Motion.Frame(at, new Pose(buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readFloat(), buf.readFloat(),
                        buf.readFloat(), buf.readFloat()), ease, buf.readList(FriendlyByteBuf::readVarInt)));
            }
            tracks.add(new Track(id, new Motion(start, frames), buf.readBoolean(), buf.readItem(), buf.readItem(), buf.readList(FriendlyByteBuf::readItem)));
        }
        return new S2CPorters(tick, tracks, buf.readList(FriendlyByteBuf::readUUID));
    }
}
