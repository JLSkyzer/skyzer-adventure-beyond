package fr.eriniumgroup.skyzer.codex.loot;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.core.config.DataDir;
import net.minecraft.resources.ResourceLocation;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;

/** Les règles de {@code config/skyzer_beyond/codex_loot.json}. Un fichier refusé laisse les règles précédentes. */
public final class CodexLootConfig {

    private static final String FILE = "codex_loot.json";
    private static final String DEFAULT = "/defaults/skyzer_beyond/" + FILE;
    private static final int MAX_RULES = 64;

    private static volatile List<CodexLootRule> rules = List.of();
    private static volatile boolean loaded;

    private CodexLootConfig() {}

    public static List<CodexLootRule> rules() {
        return rules;
    }

    /** @return les erreurs, vide si tout va bien */
    public static synchronized List<String> reload() {
        try {
            Path file = DataDir.root().resolve(FILE);
            rules = parse(Files.readString(file, StandardCharsets.UTF_8));
            loaded = true;
            return List.of();
        } catch (IOException | RuntimeException e) {
            SkyzerBeyond.LOGGER.error("[Codex] {} refused: {}; {}", FILE, e.getMessage(),
                    loaded ? "the previous rules stay in place" : "using the default rules");
            if (!loaded) {
                rules = shipped();
            }
            return List.of(FILE + ": " + e.getMessage());
        }
    }

    public static List<CodexLootRule> shipped() {
        try (InputStream in = CodexLootConfig.class.getResourceAsStream(DEFAULT)) {
            return parse(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException | RuntimeException e) {
            SkyzerBeyond.LOGGER.error("[Codex] could not read the default rules", e);
            return List.of();
        }
    }

    public static List<CodexLootRule> parse(String json) {
        JsonElement root = JsonParser.parseString(json.startsWith("﻿") ? json.substring(1) : json);
        if (!root.isJsonObject() || !(root.getAsJsonObject().get("rules") instanceof JsonArray array)
                || array.size() > MAX_RULES) {
            throw new IllegalArgumentException("object {\"rules\": [...]} expected (at most " + MAX_RULES + " rules)");
        }
        List<CodexLootRule> out = new ArrayList<>();
        for (JsonElement e : array) {
            out.add(rule(e.getAsJsonObject()));
        }
        return List.copyOf(out);
    }

    private static CodexLootRule rule(JsonObject o) {
        for (String key : o.keySet()) {
            if (!Set.of("tables", "structures", "only_chests", "chance", "collections").contains(key)) {
                throw new IllegalArgumentException("unknown field '" + key + "'");
            }
        }
        List<String> tables = strings(o.get("tables"));
        List<String> structures = strings(o.get("structures"));
        for (String s : structures) {
            if (ResourceLocation.tryParse(s.startsWith("#") ? s.substring(1) : s) == null) {
                throw new IllegalArgumentException("invalid structure: " + s);
            }
        }
        if (tables.isEmpty() && structures.isEmpty()) {
            throw new IllegalArgumentException("a rule requires 'tables' or 'structures'");
        }
        boolean onlyChests = !o.has("only_chests") || o.get("only_chests").getAsBoolean();
        double chance = o.get("chance") == null ? -1 : o.get("chance").getAsDouble();
        if (!(chance >= 0 && chance <= 1)) {
            throw new IllegalArgumentException("chance expected between 0 and 1");
        }
        Map<String, Integer> weights = new LinkedHashMap<>();
        if (o.get("collections") != null) {
            o.getAsJsonObject("collections").entrySet().forEach(x -> {
                int weight = x.getValue().getAsInt();
                if (weight < 1 || weight > 1_000_000) {
                    throw new IllegalArgumentException("weight expected from 1 to 1000000: " + x.getKey());
                }
                weights.put(x.getKey(), weight);
            });
        }
        if (weights.isEmpty()) {
            throw new IllegalArgumentException("'collections' is empty");
        }
        // l'ordre est gardé : le tirage pondéré doit être reproductible
        return new CodexLootRule(tables, structures, onlyChests, chance, java.util.Collections.unmodifiableMap(weights));
    }

    private static List<String> strings(@Nullable JsonElement e) {
        List<String> out = new ArrayList<>();
        if (e != null) {
            e.getAsJsonArray().forEach(x -> out.add(x.getAsString()));
        }
        return List.copyOf(out);
    }

    /** {@code null} : relit le fichier. */
    public static synchronized void setForTest(@Nullable List<CodexLootRule> test) {
        if (test == null) {
            reload();
        } else {
            rules = List.copyOf(test);
        }
    }
}
