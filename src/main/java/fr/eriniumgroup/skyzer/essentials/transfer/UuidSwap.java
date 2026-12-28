package fr.eriniumgroup.skyzer.essentials.transfer;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Échange deux identifiants de joueur dans des octets, sans lire le format : chaque écriture d'un identifiant est remplacée
 * par une autre de même longueur (seize octets, deux moitiés séparées, texte avec ou sans tirets). Refaire l'échange l'annule.
 */
public final class UuidSwap {

    private record Pair(byte[] a, byte[] b) {}

    private final List<Pair> pairs = new ArrayList<>();

    public UuidSwap(UUID a, UUID b) {
        if (a.equals(b)) {
            throw new IllegalArgumentException("same player");
        }
        pairs.add(new Pair(half(a.getMostSignificantBits()), half(b.getMostSignificantBits())));
        pairs.add(new Pair(half(a.getLeastSignificantBits()), half(b.getLeastSignificantBits())));
        for (boolean upper : new boolean[]{false, true}) {
            for (boolean dashes : new boolean[]{true, false}) {
                pairs.add(new Pair(text(a, upper, dashes), text(b, upper, dashes)));
            }
        }
    }

    private static byte[] half(long v) {
        return ByteBuffer.allocate(8).putLong(v).array();
    }

    private static byte[] text(UUID id, boolean upper, boolean dashes) {
        String s = dashes ? id.toString() : id.toString().replace("-", "");
        return (upper ? s.toUpperCase(java.util.Locale.ROOT) : s).getBytes(StandardCharsets.US_ASCII);
    }

    /** Remplace sur place ; rend le nombre de remplacements. */
    public int apply(byte[] data) {
        int n = 0;
        for (int i = 0; i < data.length; ) {
            int step = 1;
            for (Pair p : pairs) {
                byte[] to = at(data, i, p.a) ? p.b : at(data, i, p.b) ? p.a : null;
                if (to != null) {
                    System.arraycopy(to, 0, data, i, to.length);
                    step = to.length;
                    n++;
                    break;
                }
            }
            i += step;
        }
        return n;
    }

    private static boolean at(byte[] data, int i, byte[] what) {
        if (data[i] != what[0] || i + what.length > data.length) {
            return false;
        }
        for (int k = 1; k < what.length; k++) {
            if (data[i + k] != what[k]) {
                return false;
            }
        }
        return true;
    }
}
