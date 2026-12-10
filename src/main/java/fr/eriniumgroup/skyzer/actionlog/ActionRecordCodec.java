package fr.eriniumgroup.skyzer.actionlog;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.util.UUID;

/** Codec binaire d'un enregistrement ; les chaînes sont tronquées à {@value #MAX_STRING} caractères. */
public final class ActionRecordCodec {

    public static final int MAX_STRING = 256;

    private ActionRecordCodec() {}

    public static void write(DataOutput out, ActionRecord r) throws IOException {
        out.writeLong(r.time());
        out.writeByte(r.type().code());
        out.writeInt(r.x());
        out.writeInt(r.y());
        out.writeInt(r.z());
        out.writeBoolean(r.actorId() != null);
        if (r.actorId() != null) {
            out.writeLong(r.actorId().getMostSignificantBits());
            out.writeLong(r.actorId().getLeastSignificantBits());
        }
        out.writeUTF(cut(r.actor()));
        out.writeUTF(cut(r.target()));
        out.writeInt(r.count());
        out.writeUTF(cut(r.extra()));
    }

    public static ActionRecord read(DataInput in) throws IOException {
        long time = in.readLong();
        byte code = in.readByte();
        ActionType type = ActionType.byCode(code).orElseThrow(() -> new IOException("type d'action inconnu : " + code));
        int x = in.readInt(), y = in.readInt(), z = in.readInt();
        UUID id = in.readBoolean() ? new UUID(in.readLong(), in.readLong()) : null;
        String actor = in.readUTF();
        String target = in.readUTF();
        int count = in.readInt();
        return new ActionRecord(time, type, x, y, z, id, actor, target, count, in.readUTF());
    }

    private static String cut(String s) {
        return s.length() <= MAX_STRING ? s : s.substring(0, MAX_STRING);
    }
}
