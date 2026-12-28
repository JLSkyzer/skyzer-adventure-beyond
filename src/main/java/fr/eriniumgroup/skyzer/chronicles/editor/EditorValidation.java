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
import fr.eriniumgroup.skyzer.chronicles.objective.AdvancementObjective;
import fr.eriniumgroup.skyzer.chronicles.objective.BreakObjective;
import fr.eriniumgroup.skyzer.chronicles.objective.CraftObjective;
import fr.eriniumgroup.skyzer.chronicles.objective.FluidObjective;
import fr.eriniumgroup.skyzer.chronicles.objective.ItemObjective;
import fr.eriniumgroup.skyzer.chronicles.objective.KillObjective;
import fr.eriniumgroup.skyzer.chronicles.objective.Objective;
import fr.eriniumgroup.skyzer.chronicles.objective.PlaceObjective;
import fr.eriniumgroup.skyzer.chronicles.objective.StatObjective;
import fr.eriniumgroup.skyzer.chronicles.objective.VisitBiomeObjective;
import fr.eriniumgroup.skyzer.chronicles.objective.VisitDimensionObjective;
import fr.eriniumgroup.skyzer.chronicles.objective.VisitStructureObjective;
import fr.eriniumgroup.skyzer.chronicles.objective.ZoneObjective;
import fr.eriniumgroup.skyzer.chronicles.reward.ChoiceReward;
import fr.eriniumgroup.skyzer.chronicles.reward.RewardTableReward;
import fr.eriniumgroup.skyzer.economy.reward.CommandReward;
import fr.eriniumgroup.skyzer.economy.reward.Reward;
import net.minecraft.advancements.Advancement;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.TagKey;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.IForgeRegistry;

import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import javax.annotation.Nullable;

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
            throw new Refusal("invalid", "missing field: " + field);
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

    /** Les objectifs nouveaux ou modifiés visent quelque chose qui existe sur ce serveur ; sinon, les noms les plus proches. */
    public static void targets(MinecraftServer server, @Nullable Quest stored, Quest q) {
        for (Objective o : q.objectives()) {
            if (stored == null || stored.objectives().stream().noneMatch(x -> x.equals(o))) {
                target(server, o);
            }
        }
    }

    private static void target(MinecraftServer server, Objective o) {
        if (o instanceof ItemObjective i) {
            known(ForgeRegistries.ITEMS, i.item(), i.tag());
        } else if (o instanceof CraftObjective c) {
            known(ForgeRegistries.ITEMS, c.item(), c.tag());
        } else if (o instanceof KillObjective k) {
            known(ForgeRegistries.ENTITY_TYPES, k.entity(), k.entityTag());
        } else if (o instanceof PlaceObjective b) {
            known(ForgeRegistries.BLOCKS, b.block(), b.blockTag());
        } else if (o instanceof BreakObjective b) {
            known(ForgeRegistries.BLOCKS, b.block(), b.blockTag());
        } else if (o instanceof FluidObjective f) {
            known(ForgeRegistries.FLUIDS, f.fluid(), f.fluidTag());
        } else if (o instanceof VisitBiomeObjective b) {
            known(server, Registries.BIOME, b.biome(), b.biomeTag());
        } else if (o instanceof VisitStructureObjective s) {
            known(server, Registries.STRUCTURE, s.structure(), s.structureTag());
        } else if (o instanceof VisitDimensionObjective d) {
            known(d.dimension(), server.levelKeys().stream().map(ResourceKey::location).toList());
        } else if (o instanceof ZoneObjective z) {
            known(z.dimension(), server.levelKeys().stream().map(ResourceKey::location).toList());
        } else if (o instanceof AdvancementObjective a) {
            known(a.advancement(), server.getAdvancements().getAllAdvancements().stream().map(Advancement::getId).toList());
        } else if (o instanceof StatObjective s) {
            known(s.stat(), BuiltInRegistries.CUSTOM_STAT.keySet());
        }
    }

    private static <T> void known(IForgeRegistry<T> registry, Optional<ResourceLocation> id, Optional<ResourceLocation> tag) {
        id.ifPresent(x -> known(x, registry.getKeys()));
        tag.ifPresent(x -> known(x, registry.tags().stream().filter(t -> !t.isEmpty()).map(t -> t.getKey().location()).toList()));
    }

    private static <T> void known(MinecraftServer server, ResourceKey<Registry<T>> key, Optional<ResourceLocation> id, Optional<ResourceLocation> tag) {
        Registry<T> registry = server.registryAccess().registryOrThrow(key);
        id.ifPresent(x -> known(x, registry.keySet()));
        tag.ifPresent(x -> known(x, registry.getTagNames().map(TagKey::location).toList()));
    }

    private static void known(ResourceLocation id, Collection<ResourceLocation> all) {
        if (!all.contains(id)) {
            List<String> near = near(id, all);
            throw new Refusal("unknown_target", id + (near.isEmpty() ? "" : " → " + String.join(", ", near)));
        }
    }

    /** Les trois noms les plus proches, faute de frappe ou mauvais mod. */
    static List<String> near(ResourceLocation id, Collection<ResourceLocation> all) {
        record Near(ResourceLocation id, int far) {}
        int limit = Math.max(2, id.getPath().length() / 2);
        return all.stream().map(x -> new Near(x, x.getPath().equals(id.getPath()) ? 0
                        : distance(id.getPath(), x.getPath()) + (x.getNamespace().equals(id.getNamespace()) ? 0 : 1)))
                .filter(n -> n.far() <= limit).sorted(Comparator.comparingInt(Near::far).thenComparing(Near::id)).limit(3)
                .map(n -> n.id().toString()).toList();
    }

    private static int distance(String a, String b) {
        int[] row = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) {
            row[j] = j;
        }
        for (int i = 1; i <= a.length(); i++) {
            int corner = row[0];
            row[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int up = row[j];
                row[j] = Math.min(Math.min(row[j - 1], up) + 1, corner + (a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1));
                corner = up;
            }
        }
        return row[b.length()];
    }

    public static void tables(ChronicleDefinitions defs, List<Reward> rewards) {
        for (Reward r : rewards) {
            String table = tableOf(r);
            if (table != null && !defs.rewardTables().containsKey(table)) {
                throw new Refusal("unknown_table", table);
            }
        }
    }

    /** La table où puise cette récompense, tirée au sort ou au choix. */
    @Nullable
    public static String tableOf(Reward r) {
        return r instanceof RewardTableReward t ? t.table() : r instanceof ChoiceReward c ? c.table() : null;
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
            if (tableOf(r) != null) {
                RewardTable table = defs.rewardTables().get(tableOf(r));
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
