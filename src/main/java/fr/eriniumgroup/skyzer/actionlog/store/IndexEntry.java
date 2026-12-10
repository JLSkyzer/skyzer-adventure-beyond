package fr.eriniumgroup.skyzer.actionlog.store;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;

/** Entrée d'index d'un segment, de taille fixe ({@value #BYTES} octets). */
public record IndexEntry(long regionKey, long offset, int length, long minTime, long maxTime, int count) {

    public static final int BYTES = 40;

    public void write(DataOutput out) throws IOException {
        out.writeLong(regionKey);
        out.writeLong(offset);
        out.writeInt(length);
        out.writeLong(minTime);
        out.writeLong(maxTime);
        out.writeInt(count);
    }

    public static IndexEntry read(DataInput in) throws IOException {
        return new IndexEntry(in.readLong(), in.readLong(), in.readInt(), in.readLong(), in.readLong(), in.readInt());
    }
}
