package fr.eriniumgroup.skyzer.earlywindow.scene;

import static org.lwjgl.opengl.GL32C.*;

/**
 * Photographie l'état OpenGL que la scène modifie et le rend après. Dans le contexte du jeu, Minecraft garde en
 * cache ce qu'il croit lié : sans remise en état, son interface se dessinerait avec nos textures.
 */
public final class GlStateGuard {

    private static final int[] CAPS = {GL_BLEND, GL_DEPTH_TEST, GL_CULL_FACE, GL_SCISSOR_TEST};

    private final int program = glGetInteger(GL_CURRENT_PROGRAM);
    private final int vao = glGetInteger(GL_VERTEX_ARRAY_BINDING);
    private final int arrayBuffer = glGetInteger(GL_ARRAY_BUFFER_BINDING);
    private final int activeTexture = glGetInteger(GL_ACTIVE_TEXTURE);
    private final int texture0;
    private final int[] viewport = new int[4];
    private final float[] clearColor = new float[4];
    private final boolean[] caps = new boolean[CAPS.length];
    private final int blendSrcRgb = glGetInteger(GL_BLEND_SRC_RGB);
    private final int blendDstRgb = glGetInteger(GL_BLEND_DST_RGB);
    private final int blendSrcAlpha = glGetInteger(GL_BLEND_SRC_ALPHA);
    private final int blendDstAlpha = glGetInteger(GL_BLEND_DST_ALPHA);

    private GlStateGuard() {
        // la scène ne se sert que de l'unité 0
        glActiveTexture(GL_TEXTURE0);
        texture0 = glGetInteger(GL_TEXTURE_BINDING_2D);
        glGetIntegerv(GL_VIEWPORT, viewport);
        glGetFloatv(GL_COLOR_CLEAR_VALUE, clearColor);
        for (int i = 0; i < CAPS.length; i++) {
            caps[i] = glIsEnabled(CAPS[i]);
        }
    }

    public static GlStateGuard save() {
        return new GlStateGuard();
    }

    public void restore() {
        glActiveTexture(GL_TEXTURE0);
        // une texture supprimée entre-temps ne se relie pas
        glBindTexture(GL_TEXTURE_2D, texture0 == 0 || glIsTexture(texture0) ? texture0 : 0);
        glActiveTexture(activeTexture);
        glUseProgram(program);
        glBindVertexArray(vao);
        glBindBuffer(GL_ARRAY_BUFFER, arrayBuffer);
        glViewport(viewport[0], viewport[1], viewport[2], viewport[3]);
        glClearColor(clearColor[0], clearColor[1], clearColor[2], clearColor[3]);
        for (int i = 0; i < CAPS.length; i++) {
            if (caps[i]) {
                glEnable(CAPS[i]);
            } else {
                glDisable(CAPS[i]);
            }
        }
        glBlendFuncSeparate(blendSrcRgb, blendDstRgb, blendSrcAlpha, blendDstAlpha);
    }
}
