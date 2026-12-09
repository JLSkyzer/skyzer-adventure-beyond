package fr.eriniumgroup.skyzer.schem;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class VarintsTest {

    @Test
    void varints() throws Exception {
        assertArrayEquals(new int[]{0, 127, 128, 300}, Varints.decode(new byte[]{0, 0x7f, (byte) 0x80, 1, (byte) 0xac, 2}, 4));
    }

    @Test
    void mauvaisCompteRefuse() {
        assertThrows(SchemFormatException.class, () -> Varints.decode(new byte[]{0, 1}, 3));
        assertThrows(SchemFormatException.class, () -> Varints.decode(new byte[]{0, 1, 2}, 2));
    }
}
