package fr.eriniumgroup.skyzer.contracts;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.chronicles.model.LocalizedText;
import fr.eriniumgroup.skyzer.contracts.draw.RewardPools;
import fr.eriniumgroup.skyzer.contracts.draw.RewardScale;
import fr.eriniumgroup.skyzer.contracts.gen.DifficultyConfig;
import fr.eriniumgroup.skyzer.contracts.gen.FilterConfig;
import fr.eriniumgroup.skyzer.contracts.gen.JsonRead;
import fr.eriniumgroup.skyzer.contracts.profile.CosmeticDefinition;
import fr.eriniumgroup.skyzer.contracts.profile.TitleDefinition;
import fr.eriniumgroup.skyzer.contracts.reputation.ReputationTier;
import fr.eriniumgroup.skyzer.contracts.reputation.TierMath;
import fr.eriniumgroup.skyzer.core.config.DataDir;
import fr.eriniumgroup.skyzer.core.progress.ReputationTiers;
import fr.eriniumgroup.skyzer.core.progress.SkyzerOrder;

import javax.annotation.Nullable;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Les fichiers modifiables des Contrats. Un fichier invalide est signalé et laissé intact : la valeur précédente est
 * conservée, ou à défaut l'exemple livré dans le jar (jamais un filtre vide).
 */
public final class ContractsFiles {

    public record Loaded(FilterConfig filters, DifficultyConfig difficulty, RewardScale rewards, RewardPools rewardPools,
                         Map<SkyzerOrder, List<ReputationTier>> reputation, Map<String, TitleDefinition> titles,
                         Map<String, CosmeticDefinition> cosmetics) {}

    /** Cadres connus des pages : la liste de {@code kit/avatar.js} et de {@code frames.css}. */
    public static final List<String> FRAMES = List.of("frame-seve", "frame-engrenage", "frame-etoiles");

    private static volatile Loaded current;
    private static volatile int generation;

    private ContractsFiles() {}

    public static Loaded get() {
        Loaded l = current;
        if (l == null) {
            synchronized (ContractsFiles.class) {
                if (current == null) {
                    apply(load(null, null, new ArrayList<>()));
                }
                l = current;
            }
        }
        return l;
    }

    /** Change à chaque relecture. */
    public static int generation() {
        return generation;
    }

    /** Relit tout depuis {@code config/skyzer_beyond/} ; rend les erreurs (une par fichier refusé). */
    public static synchronized List<String> reload() {
        List<String> errors = new ArrayList<>();
        apply(load(DataDir.root(), current, errors));
        return errors;
    }

    private static void apply(Loaded l) {
        current = l;
        generation++;
        for (SkyzerOrder o : SkyzerOrder.values()) {
            List<ReputationTier> tiers = l.reputation().getOrDefault(o, List.of());
            ReputationTiers.set(o, tiers.isEmpty() ? new long[0]
                    : TierMath.thresholdsOf(tiers.stream().map(ReputationTier::min).toList()));
        }
    }

    static Loaded load(@Nullable Path root, @Nullable Loaded previous, List<String> errors) {
        FilterConfig filters = read(root, "contracts/filters.json", FilterConfig::parse,
                previous == null ? null : previous.filters(), errors);
        DifficultyConfig difficulty = read(root, "contracts/difficulty.json", DifficultyConfig::parse,
                previous == null ? null : previous.difficulty(), errors);
        RewardScale rewards = read(root, "contracts/rewards.json", RewardScale::parse,
                previous == null ? null : previous.rewards(), errors);
        Map<SkyzerOrder, List<RewardPools.Weighted>> pools = new EnumMap<>(SkyzerOrder.class);
        for (SkyzerOrder o : SkyzerOrder.values()) {
            // un pool refusé reste vide : les Contrats paient leur barème sans objet tiré
            pools.put(o, read(root, "contracts/reward_pools/" + o.id() + ".json", RewardPools::parse, null, errors));
        }
        Map<SkyzerOrder, List<ReputationTier>> reputation = read(root, "contracts/reputation.json",
                ContractsFiles::parseReputation, previous == null ? null : previous.reputation(), errors);
        Map<String, TitleDefinition> titles = new LinkedHashMap<>(read(root, "titles/titles.json",
                ContractsFiles::parseTitles, previous == null ? null : previous.titles(), errors));
        // titres du Codex : fichier à part, donc installé aussi là où titles.json existait déjà ; titles.json prime
        read(root, "titles/titles_codex.json", ContractsFiles::parseTitles, null, errors).forEach(titles::putIfAbsent);
        Map<String, CosmeticDefinition> cosmetics = read(root, "cosmetics/cosmetics.json",
                ContractsFiles::parseCosmetics, previous == null ? null : previous.cosmetics(), errors);
        return new Loaded(filters, difficulty, rewards, new RewardPools(pools), reputation, titles, cosmetics);
    }

    private static <T> T read(@Nullable Path root, String name, Function<JsonElement, T> parser, @Nullable T previous,
                              List<String> errors) {
        if (root != null) {
            Path file = root.resolve(name);
            if (Files.isRegularFile(file)) {
                try {
                    return parser.apply(json(Files.readAllBytes(file)));
                } catch (IOException | RuntimeException e) {
                    errors.add(name + " : " + e.getMessage());
                    SkyzerBeyond.LOGGER.error("[Contrats] fichier refusé, conservé tel quel : {} ({})", file,
                            e.getMessage());
                    if (previous != null) {
                        return previous;
                    }
                }
            }
        }
        try (InputStream in = SkyzerBeyond.class.getResourceAsStream("/defaults/skyzer_beyond/" + name)) {
            if (in == null) {
                throw new IllegalStateException("exemple absent du jar : " + name);
            }
            return parser.apply(json(in.readAllBytes()));
        } catch (IOException e) {
            throw new IllegalStateException("exemple illisible : " + name, e);
        }
    }

    private static JsonElement json(byte[] raw) {
        int start = raw.length >= 3 && (raw[0] & 0xFF) == 0xEF && (raw[1] & 0xFF) == 0xBB && (raw[2] & 0xFF) == 0xBF ? 3 : 0;
        return JsonParser.parseString(new String(raw, start, raw.length - start, StandardCharsets.UTF_8));
    }

    private static LocalizedText text(JsonElement e, String where) {
        if (e == null) {
            throw new IllegalArgumentException(where + " : texte attendu");
        }
        return LocalizedText.CODEC.parse(JsonOps.INSTANCE, e).result()
                .orElseThrow(() -> new IllegalArgumentException(where + " : texte invalide"));
    }

    private static String id(JsonElement e, String where) {
        String s = JsonRead.string(e, where);
        if (!s.matches("[a-z0-9_]{1,48}")) {
            throw new IllegalArgumentException(where + " : identifiant [a-z0-9_] attendu : " + s);
        }
        return s;
    }

    static Map<SkyzerOrder, List<ReputationTier>> parseReputation(JsonElement root) {
        JsonObject o = JsonRead.object(root, "reputation.json");
        Map<SkyzerOrder, List<ReputationTier>> out = new EnumMap<>(SkyzerOrder.class);
        for (SkyzerOrder order : SkyzerOrder.values()) {
            List<ReputationTier> tiers = new ArrayList<>();
            if (o.has(order.id())) {
                for (JsonElement e : JsonRead.array(o.get(order.id()), order.id())) {
                    JsonObject t = JsonRead.object(e, order.id());
                    tiers.add(new ReputationTier(id(t.get("id"), "id"), text(t.get("name"), "name"),
                            JsonRead.integer(t.get("min"), "min", 0, 1_000_000_000L),
                            JsonRead.strings(t, "titles"), JsonRead.strings(t, "cosmetics")));
                }
                TierMath.thresholdsOf(tiers.stream().map(ReputationTier::min).toList());
            }
            out.put(order, List.copyOf(tiers));
        }
        return out;
    }

    static Map<String, TitleDefinition> parseTitles(JsonElement root) {
        Map<String, TitleDefinition> out = new LinkedHashMap<>();
        for (JsonElement e : JsonRead.array(JsonRead.object(root, "titles.json").get("titles"), "titles")) {
            JsonObject t = JsonRead.object(e, "titles");
            String id = id(t.get("id"), "id");
            String color = t.has("color") ? JsonRead.string(t.get("color"), "color") : "#ffffff";
            if (!color.matches("#[0-9a-fA-F]{6}")) {
                throw new IllegalArgumentException("color : #RRGGBB attendu : " + color);
            }
            if (out.put(id, new TitleDefinition(id, text(t.get("text"), "text"), color)) != null) {
                throw new IllegalArgumentException("titre en double : " + id);
            }
        }
        return out;
    }

    static Map<String, CosmeticDefinition> parseCosmetics(JsonElement root) {
        Map<String, CosmeticDefinition> out = new LinkedHashMap<>();
        for (JsonElement e : JsonRead.array(JsonRead.object(root, "cosmetics.json").get("cosmetics"), "cosmetics")) {
            JsonObject c = JsonRead.object(e, "cosmetics");
            String id = id(c.get("id"), "id");
            String type = JsonRead.string(c.get("type"), "type");
            LocalizedText name = text(c.get("name"), "name");
            CosmeticDefinition def;
            if (type.equals("particle")) {
                def = new CosmeticDefinition(id, CosmeticDefinition.Kind.PARTICLE,
                        JsonRead.string(c.get("particle"), "particle"),
                        (int) JsonRead.integer(c, "count", 2, 1, 10), null, name);
            } else if (type.equals("frame")) {
                String css = JsonRead.string(c.get("css"), "css");
                if (!FRAMES.contains(css)) {
                    SkyzerBeyond.LOGGER.warn("[Contrats] cadre inconnu des pages, cosmétique ignoré : {} ({})", id, css);
                    continue;
                }
                def = new CosmeticDefinition(id, CosmeticDefinition.Kind.FRAME, null, 0, css, name);
            } else {
                throw new IllegalArgumentException("type : particle ou frame : " + type);
            }
            if (out.put(id, def) != null) {
                throw new IllegalArgumentException("cosmétique en double : " + id);
            }
        }
        return out;
    }
}
