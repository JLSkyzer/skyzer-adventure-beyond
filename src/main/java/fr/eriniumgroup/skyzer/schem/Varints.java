package fr.eriniumgroup.skyzer.schem;

/** Entiers de longueur variable LEB128 non signés, tels que les écrit le format Sponge. */
public final class Varints {

    private Varints() {}

    public static int[] decode(byte[] data, int expectedCount) throws SchemFormatException {
        int[] out = new int[expectedCount];
        int n = 0, i = 0;
        while (i < data.length) {
            int value = 0, shift = 0;
            while (true) {
                if (i >= data.length) {
                    throw new SchemFormatException("BlockData : varint tronqué");
                }
                int b = data[i++] & 0xFF;
                value |= (b & 0x7F) << shift;
                if ((b & 0x80) == 0) {
                    break;
                }
                shift += 7;
                if (shift > 28) {
                    throw new SchemFormatException("BlockData : varint trop long");
                }
            }
            if (n >= expectedCount) {
                throw new SchemFormatException("BlockData : trop de valeurs (attendu " + expectedCount + ")");
            }
            out[n++] = value;
        }
        if (n != expectedCount) {
            throw new SchemFormatException("BlockData : " + n + " valeurs pour " + expectedCount + " cases");
        }
        return out;
    }
}
