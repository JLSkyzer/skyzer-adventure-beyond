package fr.eriniumgroup.skyzer.actionlog.store;

import fr.eriniumgroup.skyzer.actionlog.ActionRecord;
import fr.eriniumgroup.skyzer.actionlog.ActionRecordCodec;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.zip.DataFormatException;
import java.util.zip.Deflater;
import java.util.zip.Inflater;

/** Un lot compressé : {@code magic, count, rawLength}, puis les enregistrements en {@code Deflater}. */
public final class Segment {

    private static final int MAGIC = 0x534B4131; // « SKA1 »
    private static final int HEADER = 12;
    private static final int MAX_RAW = 64 * 1024 * 1024;

    /** Nombre de décodages, pour vérifier en test que l'index évite les lectures inutiles. */
    static final AtomicInteger DECODED = new AtomicInteger();

    private Segment() {}

    public static byte[] encode(List<ActionRecord> records) throws IOException {
        ByteArrayOutputStream raw = new ByteArrayOutputStream(records.size() * 64);
        DataOutputStream out = new DataOutputStream(raw);
        for (ActionRecord r : records) {
            ActionRecordCodec.write(out, r);
        }
        byte[] data = raw.toByteArray();
        ByteArrayOutputStream packed = new ByteArrayOutputStream(data.length / 3 + HEADER);
        DataOutputStream head = new DataOutputStream(packed);
        head.writeInt(MAGIC);
        head.writeInt(records.size());
        head.writeInt(data.length);
        Deflater deflater = new Deflater(6);
        try {
            deflater.setInput(data);
            deflater.finish();
            byte[] buf = new byte[8192];
            while (!deflater.finished()) {
                packed.write(buf, 0, deflater.deflate(buf));
            }
        } finally {
            deflater.end();
        }
        return packed.toByteArray();
    }

    public static List<ActionRecord> decode(byte[] segment) throws IOException {
        DECODED.incrementAndGet();
        if (segment.length < HEADER) {
            throw new IOException("segment trop court");
        }
        ByteBuffer head = ByteBuffer.wrap(segment, 0, HEADER);
        int magic = head.getInt(), count = head.getInt(), rawLength = head.getInt();
        if (magic != MAGIC || count < 0 || rawLength < 0 || rawLength > MAX_RAW) {
            throw new IOException("en-tête de segment invalide");
        }
        byte[] data = new byte[rawLength];
        Inflater inflater = new Inflater();
        try {
            inflater.setInput(segment, HEADER, segment.length - HEADER);
            int done = 0;
            while (done < rawLength) {
                int n = inflater.inflate(data, done, rawLength - done);
                if (n == 0) {
                    throw new IOException("segment tronqué");
                }
                done += n;
            }
        } catch (DataFormatException e) {
            throw new IOException("segment illisible", e);
        } finally {
            inflater.end();
        }
        DataInputStream in = new DataInputStream(new ByteArrayInputStream(data));
        List<ActionRecord> out = new ArrayList<>(Math.min(count, 4096));
        for (int i = 0; i < count; i++) {
            out.add(ActionRecordCodec.read(in));
        }
        return out;
    }
}
