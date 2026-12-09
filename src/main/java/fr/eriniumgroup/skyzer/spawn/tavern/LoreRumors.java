package fr.eriniumgroup.skyzer.spawn.tavern;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.core.config.DataDir;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Rumeurs de lore écrites par Killian : {@code config/skyzer_beyond/taverne/rumeurs_lore.json}, {@code [{"fr_fr":…,"en_us":…}]}, 3 tirées par jour. */
public final class LoreRumors implements RumorSource {

    public static final int PER_DAY = 3;

    @Override
    public String id() {
        return "lore";
    }

    @Override
    public List<Rumor> rumors(ServerLevel level, BlockPos boardPos, RandomSource random) {
        List<Map<String, String>> all = read(DataDir.of("taverne").resolve("rumeurs_lore.json"));
        List<Map<String, String>> shuffled = new ArrayList<>(all);
        Collections.shuffle(shuffled, new java.util.Random(random.nextLong()));
        List<Rumor> out = new ArrayList<>();
        for (Map<String, String> m : shuffled.subList(0, Math.min(PER_DAY, shuffled.size()))) {
            String fallback = m.getOrDefault("en_us", m.values().stream().findFirst().orElse(""));
            out.add(new Rumor(id(), Component.literal(fallback), null, 0, m));
        }
        return out;
    }

    /** Lecture tolérante : un fichier invalide est signalé et laissé intact. */
    static List<Map<String, String>> read(Path file) {
        List<Map<String, String>> out = new ArrayList<>();
        if (!Files.isRegularFile(file)) {
            return out;
        }
        try {
            JsonArray array = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonArray();
            for (JsonElement e : array) {
                JsonObject o = e.getAsJsonObject();
                Map<String, String> m = new HashMap<>();
                for (String lang : List.of("fr_fr", "en_us")) {
                    if (o.has(lang) && !o.get(lang).getAsString().isBlank() && o.get(lang).getAsString().length() <= 400) {
                        m.put(lang, o.get(lang).getAsString());
                    }
                }
                if (!m.isEmpty()) {
                    out.add(m);
                }
            }
        } catch (Exception ex) {
            SkyzerBeyond.LOGGER.error("[skyzer_beyond] rumeurs de lore invalides ignorées, fichier conservé : {} ({})", file, ex.getMessage());
            return new ArrayList<>();
        }
        return out;
    }
}
