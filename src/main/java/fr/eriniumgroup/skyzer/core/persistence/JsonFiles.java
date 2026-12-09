package fr.eriniumgroup.skyzer.core.persistence;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import fr.eriniumgroup.skyzer.SkyzerBeyond;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

/** Lecture JSON tolérante : un fichier invalide est signalé et laissé intact, jamais réécrit (§15). */
public final class JsonFiles {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private JsonFiles() {}

    public static <T> Optional<T> read(Path file, Codec<T> codec) {
        if (!Files.isRegularFile(file)) {
            return Optional.empty();
        }
        try {
            byte[] raw = Files.readAllBytes(file);
            int start = (raw.length >= 3 && (raw[0] & 0xFF) == 0xEF && (raw[1] & 0xFF) == 0xBB && (raw[2] & 0xFF) == 0xBF) ? 3 : 0;
            String text = new String(raw, start, raw.length - start, StandardCharsets.UTF_8);
            JsonElement json = JsonParser.parseString(text);
            DataResult<T> result = codec.parse(JsonOps.INSTANCE, json);
            Optional<DataResult.PartialResult<T>> err = result.error();
            if (err.isPresent()) {
                return invalid(file, err.get().message());
            }
            return result.result();
        } catch (Exception e) {
            return invalid(file, e.getMessage());
        }
    }

    private static <T> Optional<T> invalid(Path file, String cause) {
        SkyzerBeyond.LOGGER.error("[skyzer_beyond] JSON invalide ignoré, fichier conservé : {} ({})", file, cause);
        return Optional.empty();
    }

    public static <T> void write(Path file, Codec<T> codec, T value) throws IOException {
        DataResult<JsonElement> r = codec.encodeStart(JsonOps.INSTANCE, value);
        Optional<DataResult.PartialResult<JsonElement>> err = r.error();
        if (err.isPresent()) {
            throw new IOException("encodage JSON impossible : " + err.get().message());
        }
        AtomicFiles.write(file, GSON.toJson(r.result().orElseThrow()));
    }
}
