package fr.eriniumgroup.skyzer.earlywindow.scene;

import static org.lwjgl.opengl.GL32C.*;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/** Programme GLSL du jar ({@code skyzer_loading/shaders/}). Un shader refusé lève : la fenêtre se replie sur Forge. */
final class ShaderProgram {

    private final int id = glCreateProgram();
    private final Map<String, Integer> uniforms = new HashMap<>();

    ShaderProgram(String vertex, String fragment) {
        int vs = compile(GL_VERTEX_SHADER, vertex);
        int fs = compile(GL_FRAGMENT_SHADER, fragment);
        glAttachShader(id, vs);
        glAttachShader(id, fs);
        glBindAttribLocation(id, 0, "aPos");
        glLinkProgram(id);
        glDeleteShader(vs);
        glDeleteShader(fs);
        if (glGetProgrami(id, GL_LINK_STATUS) == GL_FALSE) {
            throw new IllegalStateException("could not link " + fragment + ": " + glGetProgramInfoLog(id));
        }
    }

    private static int compile(int type, String file) {
        String source;
        try (InputStream in = ShaderProgram.class.getClassLoader()
                .getResourceAsStream(LayerSource.JAR_ROOT + "shaders/" + file)) {
            if (in == null) {
                throw new IllegalStateException("missing shader: " + file);
            }
            source = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("unreadable shader: " + file, e);
        }
        int shader = glCreateShader(type);
        glShaderSource(shader, source);
        glCompileShader(shader);
        if (glGetShaderi(shader, GL_COMPILE_STATUS) == GL_FALSE) {
            throw new IllegalStateException("could not compile " + file + ": " + glGetShaderInfoLog(shader));
        }
        return shader;
    }

    void use() {
        glUseProgram(id);
    }

    int uniform(String name) {
        return uniforms.computeIfAbsent(name, n -> glGetUniformLocation(id, n));
    }

    void delete() {
        glDeleteProgram(id);
    }
}
