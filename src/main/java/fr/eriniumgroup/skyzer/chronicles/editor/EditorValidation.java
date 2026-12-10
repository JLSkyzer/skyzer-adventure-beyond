package fr.eriniumgroup.skyzer.chronicles.editor;

import com.google.gson.JsonObject;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import fr.eriniumgroup.skyzer.chronicles.model.ChronicleDefinitions;
import fr.eriniumgroup.skyzer.chronicles.model.ChronicleIds;
import fr.eriniumgroup.skyzer.chronicles.model.DependencyGraph;
import fr.eriniumgroup.skyzer.chronicles.model.LocalizedText;
import fr.eriniumgroup.skyzer.chronicles.model.Quest;
import fr.eriniumgroup.skyzer.chronicles.model.RewardTable;
import fr.eriniumgroup.skyzer.chronicles.reward.RewardTableReward;
import fr.eriniumgroup.skyzer.economy.reward.CommandReward;
import fr.eriniumgroup.skyzer.economy.reward.Reward;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Contrôles d'une saisie du staff avant écriture ; toute erreur est un {@link Refusal}. */
public final class EditorValidation {

    /** Refus affiché dans l'éditeur : clé sous {@code skyzer_beyond.chronicles.editor.} et détail technique. */
    public static final class Refusal extends RuntimeException {
        public final String key;

        public Refusal(String key, String detail) {
            super(detail);
            this.key = key;
        }
    }

    private EditorValidation() {}

    public static <T> T decode(Codec<T> codec, JsonObject in, String field) {
        if (!in.has(field) || !in.get(field).isJsonObject()) {
            throw new Refusal("invalid", "champ absent : " + field);
        }
        DataResult<T> r = codec.parse(JsonOps.INSTANCE, in.get(field));
        if (r.error().isPresent()) {
            throw new Refusal("invalid", r.error().get().message());
        }
        return r.result().orElseThrow(() -> new Refusal("invalid", field));
    }

    public static String id(JsonObject in, String field) {
        String v = in.has(field) && in.get(field).isJsonPrimitive() ? in.get(field).getAsString() : null;
        if (!ChronicleIds.valid(v)) {
            throw new Refusal("invalid_id", String.valueOf(v));
        }
        return v;
    }

    public static void texts(LocalizedText title, LocalizedText description) {
        length(title, ChronicleIds.MAX_TITLE);
        if (description != null) {
            length(description, ChronicleIds.MAX_DESCRIPTION);
        }
    }

    private static void length(LocalizedText t, int max) {
        if (t.byLocale().values().stream().anyMatch(v -> v.length() > max)) {
            throw new Refusal("too_long", "> " + max);
        }
    }

    public static void quest(ChronicleDefinitions defs, Quest q) {
        texts(q.title(), q.description());
        repeatDelay(q);
        for (String d : q.dependencies().quests()) {
            if (d.equals(q.id())) {
                throw new Refusal("cycle", d);
            }
        }
        tables(defs, q.rewards());
        cycle(defs, q);
    }

    public static void tables(ChronicleDefinitions defs, List<Reward> rewards) {
        for (Reward r : rewards) {
            if (r instanceof RewardTableReward t && !defs.rewardTables().containsKey(t.table())) {
                throw new Refusal("unknown_table", t.table());
            }
        }
    }

    /** Refuse un cycle passant par la quête ; ceux qui existent ailleurs ne bloquent pas. */
    public static void cycle(ChronicleDefinitions defs, Quest changed) {
        Map<String, List<String>> edges = new LinkedHashMap<>();
        defs.quests().values().forEach(q -> edges.put(q.id(), q.dependencies().quests()));
        edges.put(changed.id(), changed.dependencies().quests());
        if (DependencyGraph.cycles(edges).stream().anyMatch(c -> c.contains(changed.id()))) {
            throw new Refusal("cycle", changed.id());
        }
    }

    /** Vrai si l'une de ces récompenses exécute une commande, directement ou par une table (absente : supposé). */
    public static boolean runsCommand(ChronicleDefinitions defs, List<Reward> rewards) {
        for (Reward r : rewards) {
            if (r instanceof CommandReward) {
                return true;
            }
            if (r instanceof RewardTableReward t) {
                RewardTable table = defs.rewardTables().get(t.table());
                if (table == null || table.entries().stream().flatMap(e -> e.rewards().stream())
                        .anyMatch(x -> x instanceof CommandReward)) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Une récompense « commande » s'exécute avec les droits du serveur. Le nœud d'édition ne suffit pas pour écrire quoi
     * que ce soit qui en contient une (quête ou table), avant comme après : rendre répétable, changer les poids d'une
     * table ou les dépendances suffirait à la multiplier.
     */
    @SafeVarargs
    public static void commands(boolean operator, ChronicleDefinitions defs, List<Reward>... states) {
        if (operator) {
            return;
        }
        for (List<Reward> rewards : states) {
            if (runsCommand(defs, rewards)) {
                throw new Refusal("command_needs_op", "command");
            }
        }
    }

    public static void repeatDelay(Quest q) {
        if (q.repeatable() && q.repeatCooldownSeconds() < Quest.MIN_REPEAT_COOLDOWN) {
            throw new Refusal("cooldown_too_short", ">= " + Quest.MIN_REPEAT_COOLDOWN + " s");
        }
    }
}
