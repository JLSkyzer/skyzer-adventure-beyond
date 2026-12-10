package fr.eriniumgroup.skyzer.earlywindow.scene;

import static org.lwjgl.opengl.GL32C.*;

/**
 * Minecraft laisse parfois des réglages de lecture des pixels (lignes ou pixels à sauter, tampon lié) : un envoi de
 * texture dans son contexte doit partir d'un état neutre et le rendre.
 */
final class PixelUnpack {

    private static final int[] NAMES = {GL_UNPACK_ALIGNMENT, GL_UNPACK_ROW_LENGTH, GL_UNPACK_SKIP_ROWS,
            GL_UNPACK_SKIP_PIXELS, GL_UNPACK_IMAGE_HEIGHT, GL_UNPACK_SKIP_IMAGES};

    private final int[] saved = new int[NAMES.length];
    private final int buffer = glGetInteger(0x88EF); // GL_PIXEL_UNPACK_BUFFER_BINDING

    private PixelUnpack() {
        for (int i = 0; i < NAMES.length; i++) {
            saved[i] = glGetInteger(NAMES[i]);
            glPixelStorei(NAMES[i], i == 0 ? 1 : 0);
        }
        glBindBuffer(GL_PIXEL_UNPACK_BUFFER, 0);
    }

    static PixelUnpack neutral() {
        return new PixelUnpack();
    }

    void restore() {
        for (int i = 0; i < NAMES.length; i++) {
            glPixelStorei(NAMES[i], saved[i]);
        }
        glBindBuffer(GL_PIXEL_UNPACK_BUFFER, buffer);
    }
}
