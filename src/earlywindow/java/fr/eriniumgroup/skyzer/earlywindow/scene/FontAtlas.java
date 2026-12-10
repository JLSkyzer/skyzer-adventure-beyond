package fr.eriniumgroup.skyzer.earlywindow.scene;

import org.lwjgl.stb.STBTTAlignedQuad;
import org.lwjgl.stb.STBTTPackContext;
import org.lwjgl.stb.STBTTPackedchar;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;

import static org.lwjgl.opengl.GL32C.*;
import static org.lwjgl.stb.STBTruetype.*;

/** Atlas de la Cinzel (OFL, copiée du kit des pages) : Latin-1 et l'apostrophe courbe. */
final class FontAtlas {

    private static final float PIXELS = 48;
    private static final int W = 1024;
    private static final int H = 512;
    private static final int FIRST = 32;
    private static final int COUNT = 224;
    private static final int CURLY_APOSTROPHE = 0x2019;

    private final STBTTPackedchar.Buffer latin = STBTTPackedchar.malloc(COUNT);
    private final STBTTPackedchar.Buffer curly = STBTTPackedchar.malloc(1);
    private final int texture;

    FontAtlas() {
        byte[] bytes;
        try (InputStream in = FontAtlas.class.getClassLoader()
                .getResourceAsStream(LayerSource.JAR_ROOT + "font/cinzel-wght.ttf")) {
            if (in == null) {
                throw new IllegalStateException("police absente du jar");
            }
            bytes = in.readAllBytes();
        } catch (IOException e) {
            throw new IllegalStateException("police illisible", e);
        }
        ByteBuffer ttf = MemoryUtil.memAlloc(bytes.length).put(bytes).flip();
        ByteBuffer bitmap = MemoryUtil.memCalloc(W * H);
        try (STBTTPackContext context = STBTTPackContext.malloc()) {
            if (!stbtt_PackBegin(context, bitmap, W, H, 0, 1)) {
                throw new IllegalStateException("atlas de police refusé");
            }
            stbtt_PackFontRange(context, ttf, 0, PIXELS, FIRST, latin);
            stbtt_PackFontRange(context, ttf, 0, PIXELS, CURLY_APOSTROPHE, curly);
            stbtt_PackEnd(context);
            texture = glGenTextures();
            glBindTexture(GL_TEXTURE_2D, texture);
            PixelUnpack unpack = PixelUnpack.neutral();
            glTexImage2D(GL_TEXTURE_2D, 0, GL_R8, W, H, 0, GL_RED, GL_UNSIGNED_BYTE, bitmap);
            unpack.restore();
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR);
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
        } finally {
            MemoryUtil.memFree(bitmap);
            MemoryUtil.memFree(ttf);
        }
    }

    float width(String text, float px) {
        float total = 0;
        for (int i = 0; i < text.length(); i++) {
            STBTTPackedchar c = glyph(text.charAt(i));
            if (c != null) {
                total += c.xadvance();
            }
        }
        return total * px / PIXELS;
    }

    private STBTTPackedchar glyph(char ch) {
        if (ch == CURLY_APOSTROPHE) {
            return curly.get(0);
        }
        char c = ch == ' ' ? ' ' : ch;
        return c >= FIRST && c < FIRST + COUNT ? latin.get(c - FIRST) : null;
    }

    /** Texte centré sur {@code centerX}, sur la ligne de base donnée ; le programme et la couleur sont déjà posés. */
    void draw(String text, float centerX, float baseline, float px, ShaderProgram program, GlQuad quad) {
        float scale = px / PIXELS;
        float x = centerX - width(text, px) / 2;
        glBindTexture(GL_TEXTURE_2D, texture);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            FloatBuffer penX = stack.floats(0);
            FloatBuffer penY = stack.floats(0);
            STBTTAlignedQuad q = STBTTAlignedQuad.malloc(stack);
            for (int i = 0; i < text.length(); i++) {
                char ch = text.charAt(i);
                if (glyph(ch) == null) {
                    continue;
                }
                boolean isCurly = ch == CURLY_APOSTROPHE;
                int index = isCurly ? 0 : (ch == ' ' ? ' ' : ch) - FIRST;
                penY.put(0, 0);
                stbtt_GetPackedQuad(isCurly ? curly : latin, W, H, index, penX, penY, q, false);
                glUniform4f(program.uniform("uRect"), x + q.x0() * scale, baseline + q.y0() * scale,
                        (q.x1() - q.x0()) * scale, (q.y1() - q.y0()) * scale);
                glUniform4f(program.uniform("uUv"), q.s0(), q.t0(), q.s1(), q.t1());
                quad.draw();
            }
        }
    }

    void delete() {
        glDeleteTextures(texture);
        latin.free();
        curly.free();
    }
}
