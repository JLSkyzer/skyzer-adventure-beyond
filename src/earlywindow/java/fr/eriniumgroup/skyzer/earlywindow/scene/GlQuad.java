package fr.eriniumgroup.skyzer.earlywindow.scene;

import static org.lwjgl.opengl.GL32C.*;

/** Le seul maillage de la scène : un carré unité, placé par le shader de sommets. */
final class GlQuad {

    private final int vao = glGenVertexArrays();
    private final int vbo = glGenBuffers();

    GlQuad() {
        glBindVertexArray(vao);
        glBindBuffer(GL_ARRAY_BUFFER, vbo);
        glBufferData(GL_ARRAY_BUFFER, new float[] {0, 0, 1, 0, 0, 1, 1, 1}, GL_STATIC_DRAW);
        glEnableVertexAttribArray(0);
        glVertexAttribPointer(0, 2, GL_FLOAT, false, 0, 0L);
        glBindVertexArray(0);
        glBindBuffer(GL_ARRAY_BUFFER, 0);
    }

    void draw() {
        glBindVertexArray(vao);
        glDrawArrays(GL_TRIANGLE_STRIP, 0, 4);
    }

    void delete() {
        glDeleteBuffers(vbo);
        glDeleteVertexArrays(vao);
    }
}
