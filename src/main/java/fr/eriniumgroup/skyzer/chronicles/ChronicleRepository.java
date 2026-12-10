package fr.eriniumgroup.skyzer.chronicles;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.chronicles.model.Chapter;
import fr.eriniumgroup.skyzer.chronicles.model.ChapterGroup;
import fr.eriniumgroup.skyzer.chronicles.model.ChronicleDefinitions;
import fr.eriniumgroup.skyzer.chronicles.model.ChronicleIds;
import fr.eriniumgroup.skyzer.chronicles.model.DependencyGraph;
import fr.eriniumgroup.skyzer.chronicles.model.Quest;
import fr.eriniumgroup.skyzer.chronicles.model.RewardTable;
import fr.eriniumgroup.skyzer.chronicles.objective.Objective;
import fr.eriniumgroup.skyzer.chronicles.objective.ObjectiveType;
import fr.eriniumgroup.skyzer.chronicles.reward.RewardTableReward;
import fr.eriniumgroup.skyzer.core.config.DataDir;
import fr.eriniumgroup.skyzer.core.persistence.JsonFiles;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Définitions des Chroniques sous {@code config/skyzer_beyond/chronicles/}. Un fichier invalide est signalé, ignoré,
 * et ne sera jamais réécrit tant qu'il n'est pas réparé (§15). Rien n'est supprimé : le retrait déplace dans
 * {@code .trash/}.
 */
public final class ChronicleRepository {

    private static ChronicleRepository instance;

    private final Path root;
    private final Set<String> broken = new LinkedHashSet<>();
    private ChronicleDefinitions definitions = ChronicleDefinitions.empty();
    private Map<ObjectiveType, List<Quest>> byType = new EnumMap<>(ObjectiveType.class);
    private Set<String> examples;

    public ChronicleRepository(Path root) {
        this.root = root;
    }

    /** Le dépôt du serveur, sur le dossier de configuration. */
    public static synchronized ChronicleRepository get() {
        if (instance == null) {
            instance = new ChronicleRepository(DataDir.of("chronicles"));
        }
        return instance;
    }

    public Path root() {
        return root;
    }

    public ChronicleDefinitions definitions() {
        return definitions;
    }

    public Set<String> brokenFiles() {
        return Set.copyOf(broken);
    }

    public List<Quest> questsWith(ObjectiveType type) {
        return byType.getOrDefault(type, List.of());
    }

    /** Pour les tests : définitions injectées sans fichiers. */
    public void loadForTest(ChronicleDefinitions defs) {
        apply(defs);
    }

    // ---------------------------------------------------------------- lecture

    public LoadReport reload() {
        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        broken.clear();
        Map<String, ChapterGroup> groups = new LinkedHashMap<>();
        Map<String, Chapter> chapters = new LinkedHashMap<>();
        Map<String, Quest> quests = new LinkedHashMap<>();
        Map<String, String> chapterOf = new LinkedHashMap<>();
        Map<String, RewardTable> tables = new LinkedHashMap<>();

        Path groupsFile = root.resolve("groups.json");
        if (Files.isRegularFile(groupsFile)) {
            read(groupsFile, ChapterGroup.LIST, errors).ifPresent(list -> list.forEach(g -> groups.put(g.id(), g)));
        }
        for (Path f : files(root.resolve("reward_tables"), errors)) {
            read(f, RewardTable.CODEC, errors).ifPresent(t -> {
                if (!(t.id() + ".json").equals(f.getFileName().toString())) {
                    refuse(f, "l'identifiant ne correspond pas au nom du fichier : " + t.id(), errors);
                } else if (nested(t)) {
                    refuse(f, "une table de récompenses ne peut pas en tirer une autre", errors);
                } else {
                    tables.put(t.id(), t);
                }
            });
        }
        for (Path dir : directories(root.resolve("chapters"), errors)) {
            Path chapterFile = dir.resolve("chapter.json");
            if (!Files.isRegularFile(chapterFile)) {
                warnings.add(relative(dir) + " : pas de chapter.json, dossier ignoré");
                continue;
            }
            Optional<Chapter> chapter = read(chapterFile, Chapter.CODEC, errors);
            if (chapter.isEmpty()) {
                continue;
            }
            Chapter c = chapter.get();
            if (!c.id().equals(dir.getFileName().toString())) {
                refuse(chapterFile, "l'identifiant ne correspond pas au nom du dossier : " + c.id(), errors);
                continue;
            }
            chapters.put(c.id(), c);
            for (Path f : files(dir.resolve("quests"), errors)) {
                read(f, Quest.CODEC, errors).ifPresent(q -> {
                    if (!(q.id() + ".json").equals(f.getFileName().toString())) {
                        refuse(f, "l'identifiant ne correspond pas au nom du fichier : " + q.id(), errors);
                    } else if (quests.containsKey(q.id())) {
                        refuse(f, "identifiant de quête déjà pris : " + q.id(), errors);
                    } else {
                        quests.put(q.id(), q);
                        chapterOf.put(q.id(), c.id());
                    }
                });
            }
        }

        chapters.values().stream().filter(c -> !groups.containsKey(c.group()))
                .forEach(c -> warnings.add("chapitre " + c.id() + " : groupe inconnu " + c.group()));
        Map<String, List<String>> edges = new LinkedHashMap<>();
        for (Quest q : quests.values()) {
            if (q.repeatable() && q.repeatCooldownSeconds() < Quest.MIN_REPEAT_COOLDOWN) {
                warnings.add("quête " + q.id() + " : délai de répétition relevé à " + Quest.MIN_REPEAT_COOLDOWN + " s");
            }
            edges.put(q.id(), q.dependencies().quests());
            for (String d : q.dependencies().quests()) {
                if (!quests.containsKey(d)) {
                    warnings.add("quête " + q.id() + " : dépendance inconnue " + d + " (ignorée)");
                }
            }
            q.rewards().stream().filter(r -> r instanceof RewardTableReward t && !tables.containsKey(t.table()))
                    .forEach(r -> warnings.add("quête " + q.id() + " : table de récompenses inconnue "
                            + ((RewardTableReward) r).table()));
        }
        DependencyGraph.cycles(edges).forEach(c -> warnings.add("cycle de dépendances : " + String.join(", ", c)));

        apply(new ChronicleDefinitions(groups, chapters, quests, chapterOf, tables));
        warnings.forEach(w -> SkyzerBeyond.LOGGER.warn("[Chroniques] {}", w));
        return new LoadReport(groups.size(), chapters.size(), quests.size(), tables.size(), errors, warnings);
    }

    private void apply(ChronicleDefinitions defs) {
        Map<ObjectiveType, List<Quest>> index = new EnumMap<>(ObjectiveType.class);
        for (Quest q : defs.quests().values()) {
            for (ObjectiveType t : q.objectives().stream().map(Objective::type).distinct().toList()) {
                index.computeIfAbsent(t, k -> new ArrayList<>()).add(q);
            }
        }
        definitions = defs;
        byType = index;
    }

    private static boolean nested(RewardTable t) {
        return t.entries().stream().flatMap(e -> e.rewards().stream()).anyMatch(r -> r instanceof RewardTableReward);
    }

    private <T> Optional<T> read(Path file, Codec<T> codec, List<String> errors) {
        try {
            String text = Files.readString(file, StandardCharsets.UTF_8);
            if (text.startsWith("﻿")) {
                text = text.substring(1);
            }
            JsonElement json = JsonParser.parseString(text);
            DataResult<T> r = codec.parse(JsonOps.INSTANCE, json);
            if (r.error().isPresent()) {
                refuse(file, r.error().get().message(), errors);
                return Optional.empty();
            }
            return r.result();
        } catch (IOException | RuntimeException e) {
            refuse(file, String.valueOf(e.getMessage()), errors);
            return Optional.empty();
        }
    }

    private void refuse(Path file, String cause, List<String> errors) {
        broken.add(relative(file));
        errors.add(relative(file) + " : " + cause);
        SkyzerBeyond.LOGGER.error("[Chroniques] {} : {}", file, cause);
    }

    private String relative(Path p) {
        return root.relativize(p).toString().replace(java.io.File.separatorChar, '/');
    }

    private List<Path> files(Path dir, List<String> errors) {
        return list(dir, errors).stream().filter(p -> Files.isRegularFile(p) && p.toString().endsWith(".json")).toList();
    }

    private List<Path> directories(Path dir, List<String> errors) {
        return list(dir, errors).stream().filter(Files::isDirectory).toList();
    }

    private List<Path> list(Path dir, List<String> errors) {
        if (!Files.isDirectory(dir)) {
            return List.of();
        }
        try (Stream<Path> s = Files.list(dir)) {
            return s.sorted().toList();
        } catch (IOException e) {
            errors.add(relative(dir) + " : " + e.getMessage());
            return List.of();
        }
    }

    // ---------------------------------------------------------------- écriture (appelant : reload ensuite)

    public void saveQuest(String chapterId, Quest q) {
        if (!definitions.chapters().containsKey(chapterId)) {
            throw new IllegalStateException("chapitre inconnu ou illisible : " + chapterId);
        }
        write("chapters/" + checked(chapterId) + "/quests/" + checked(q.id()) + ".json", Quest.CODEC, q);
    }

    public void saveChapter(Chapter c) {
        write("chapters/" + checked(c.id()) + "/chapter.json", Chapter.CODEC, c);
    }

    public void saveGroups(List<ChapterGroup> groups) {
        write("groups.json", ChapterGroup.LIST, groups);
    }

    public void saveRewardTable(RewardTable t) {
        write("reward_tables/" + checked(t.id()) + ".json", RewardTable.CODEC, t);
    }

    public void deleteQuest(String questId) {
        String chapter = definitions.chapterOfQuest().get(questId);
        if (chapter == null) {
            throw new IllegalStateException("quête inconnue : " + questId);
        }
        trash("chapters/" + checked(chapter) + "/quests/" + checked(questId) + ".json", questId, ".json");
    }

    public void deleteChapter(String chapterId) {
        String dir = "chapters/" + checked(chapterId);
        if (broken.stream().anyMatch(b -> b.startsWith(dir + "/"))) {
            throw new IllegalStateException("chapitre contenant un fichier illisible : " + chapterId);
        }
        trash(dir, chapterId, "");
    }

    public void deleteRewardTable(String id) {
        trash("reward_tables/" + checked(id) + ".json", id, ".json");
    }

    private static String checked(String id) {
        if (!ChronicleIds.valid(id)) {
            throw new IllegalArgumentException("identifiant invalide : " + id);
        }
        return id;
    }

    private <T> void write(String relative, Codec<T> codec, T value) {
        if (broken.contains(relative)) {
            throw new IllegalStateException("fichier illisible, à réparer avant toute écriture : " + relative);
        }
        try {
            JsonFiles.write(root.resolve(relative), codec, value);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private void trash(String relative, String id, String suffix) {
        if (broken.contains(relative)) {
            throw new IllegalStateException("fichier illisible : " + relative);
        }
        Path source = root.resolve(relative);
        if (!Files.exists(source)) {
            return;
        }
        try {
            Path trash = root.resolve(".trash");
            Files.createDirectories(trash);
            Files.move(source, trash.resolve(id + "-" + System.currentTimeMillis() + suffix), StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Vrai pour un fichier d'exemple du jar : supprimé, il est recopié au prochain démarrage. */
    public synchronized boolean isExample(String relativePath) {
        if (examples == null) {
            examples = new LinkedHashSet<>();
            try (InputStream in = SkyzerBeyond.class.getResourceAsStream("/defaults/skyzer_beyond/index.txt")) {
                if (in != null) {
                    new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().map(String::strip).forEach(examples::add);
                }
            } catch (IOException e) {
                SkyzerBeyond.LOGGER.warn("[Chroniques] liste des exemples illisible", e);
            }
        }
        return examples.contains("chronicles/" + relativePath);
    }
}
