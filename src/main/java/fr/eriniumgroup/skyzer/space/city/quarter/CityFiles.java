package fr.eriniumgroup.skyzer.space.city.quarter;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.core.config.DataDir;
import fr.eriniumgroup.skyzer.economy.reward.Reward;
import fr.eriniumgroup.skyzer.space.city.quarter.riddle.Riddle;
import fr.eriniumgroup.skyzer.space.city.quarter.riddle.RiddleBook;
import fr.eriniumgroup.skyzer.space.city.quarter.riddle.Sky;
import net.minecraft.util.RandomSource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** {@code config/skyzer_beyond/city/} : récompenses des quartiers et énigmes, relues au démarrage. */
public final class CityFiles {

    public record Rewards(List<Reward> first, List<Reward> repeat) {}

    private static volatile Map<Quarter, Rewards> rewards = new EnumMap<>(Quarter.class);
    private static volatile List<Riddle> riddles = List.of();
    private static volatile Optional<Sky> sky = Optional.empty();
    private static volatile List<Reward> resonance = List.of();

    /** Bonus d'une réussite pendant la Résonance (clé {@code resonance}). */
    public static List<Reward> resonanceBonus() {
        return resonance;
    }

    private CityFiles() {}

    public static Rewards rewards(Quarter q) {
        return rewards.getOrDefault(q, new Rewards(List.of(), List.of()));
    }

    public static List<Riddle> riddles(Quarter q) {
        return riddles.stream().filter(r -> r.quarter().equals(q.id())).toList();
    }

    /** Une énigme pour ce quartier ; à l'Observatoire, une suite d'étoiles différente à chaque fois. */
    public static Optional<Riddle> draw(Quarter q, RandomSource random) {
        if (q == Quarter.OBSERVATORY && sky.isPresent()) {
            return sky.map(s -> s.draw(q.id(), random));
        }
        List<Riddle> pool = riddles(q);
        return pool.isEmpty() ? Optional.empty() : Optional.of(pool.get(random.nextInt(pool.size())));
    }

    public static void reload() {
        Path dir = DataDir.of("city");
        String quarters = read(dir.resolve("quarters.json"));
        if (quarters != null) {
            rewards = parseRewards(quarters);
            try {
                resonance = list(JsonParser.parseString(quarters).getAsJsonObject(), "resonance");
            } catch (RuntimeException e) {
                SkyzerBeyond.LOGGER.error("[City] unreadable Resonance bonus: {}", e.toString());
            }
        }
        String json = read(dir.resolve("riddles.json"));
        if (json != null) {
            List<String> errors = new ArrayList<>();
            riddles = RiddleBook.parse(json, errors);
            sky = RiddleBook.sky(json, errors);
            errors.forEach(e -> SkyzerBeyond.LOGGER.error("[City] {}", e));
        }
    }

    static Map<Quarter, Rewards> parseRewards(String json) {
        Map<Quarter, Rewards> out = new EnumMap<>(Quarter.class);
        try {
            JsonObject root = JsonParser.parseString(json).getAsJsonObject();
            for (Quarter q : Quarter.values()) {
                if (root.has(q.id())) {
                    JsonObject o = root.getAsJsonObject(q.id());
                    out.put(q, new Rewards(list(o, "first"), list(o, "repeat")));
                }
            }
        } catch (RuntimeException e) {
            SkyzerBeyond.LOGGER.error("[City] unreadable quarters.json: {}", e.toString());
        }
        return out;
    }

    private static List<Reward> list(JsonObject o, String key) {
        if (!o.has(key)) {
            return List.of();
        }
        return Reward.CODEC.listOf().parse(JsonOps.INSTANCE, o.get(key))
                .resultOrPartial(err -> SkyzerBeyond.LOGGER.error("[City] unreadable reward: {}", err)).orElse(List.of());
    }

    private static String read(Path file) {
        try {
            return Files.isRegularFile(file) && Files.size(file) < 1_000_000
                    ? Files.readString(file, StandardCharsets.UTF_8) : null;
        } catch (IOException e) {
            SkyzerBeyond.LOGGER.error("[City] could not read {}", file, e);
            return null;
        }
    }
}
