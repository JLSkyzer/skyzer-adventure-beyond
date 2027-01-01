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
import fr.eriniumgroup.skyzer.chronicles.model.LocalizedText;
import fr.eriniumgroup.skyzer.chronicles.model.Quest;
import fr.eriniumgroup.skyzer.chronicles.model.RewardTable;
import fr.eriniumgroup.skyzer.chronicles.objective.ObjectiveType;
import fr.eriniumgroup.skyzer.chronicles.reward.RewardTableReward;
import fr.eriniumgroup.skyzer.core.config.DataDir;
import fr.eriniumgroup.skyzer.core.persistence.JsonFiles;
import fr.eriniumgroup.skyzer.economy.reward.Reward;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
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
        return definitions.questsWith(type);
    }

    /** Pour les tests : définitions injectées sans fichiers. */
    public void loadForTest(ChronicleDefinitions defs) {
        definitions = defs;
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
                    refuse(f, "the id does not match the file name: " + t.id(), errors);
                } else if (nested(t)) {
                    refuse(f, "a reward table cannot draw from another one", errors);
                } else {
                    tables.put(t.id(), t);
                }
            });
        }
        for (Path dir : directories(root.resolve("chapters"), errors)) {
            Path chapterFile = dir.resolve("chapter.json");
            if (!Files.isRegularFile(chapterFile)) {
                warnings.add(relative(dir) + ": no chapter.json, folder ignored");
                continue;
            }
            Optional<Chapter> chapter = read(chapterFile, Chapter.CODEC, errors);
            if (chapter.isEmpty()) {
                continue;
            }
            Chapter c = chapter.get();
            if (!c.id().equals(dir.getFileName().toString())) {
                refuse(chapterFile, "the id does not match the folder name: " + c.id(), errors);
                continue;
            }
            chapters.put(c.id(), c);
            for (Path f : files(dir.resolve("quests"), errors)) {
                read(f, Quest.CODEC, errors).ifPresent(q -> {
                    if (!(q.id() + ".json").equals(f.getFileName().toString())) {
                        refuse(f, "the id does not match the file name: " + q.id(), errors);
                    } else if (quests.containsKey(q.id())) {
                        refuse(f, "quest id already taken: " + q.id(), errors);
                    } else {
                        quests.put(q.id(), q);
                        chapterOf.put(q.id(), c.id());
                    }
                });
            }
        }

        chapters.values().stream().filter(c -> !groups.containsKey(c.group()))
                .forEach(c -> warnings.add("chapter " + c.id() + ": unknown group " + c.group()));
        Map<String, List<String>> edges = new LinkedHashMap<>();
        for (Quest q : quests.values()) {
            if (q.repeatable() && q.repeatCooldownSeconds() < Quest.MIN_REPEAT_COOLDOWN) {
                warnings.add("quest " + q.id() + ": repeat delay raised to " + Quest.MIN_REPEAT_COOLDOWN + " s");
            }
            edges.put(q.id(), q.dependencies().quests());
            for (String d : q.dependencies().quests()) {
                if (!quests.containsKey(d)) {
                    warnings.add("quest " + q.id() + ": unknown dependency " + d + " (locked until it exists)");
                }
            }
            q.rewards().stream().filter(r -> r instanceof RewardTableReward t && !tables.containsKey(t.table()))
                    .forEach(r -> warnings.add("quest " + q.id() + ": unknown reward table "
                            + ((RewardTableReward) r).table()));
        }
        DependencyGraph.cycles(edges).forEach(c -> warnings.add("dependency cycle: " + String.join(", ", c)));

        definitions = new ChronicleDefinitions(groups, chapters, quests, chapterOf, tables);
        warnings.forEach(w -> SkyzerBeyond.LOGGER.warn("[Chronicles] {}", w));
        return new LoadReport(groups.size(), chapters.size(), quests.size(), tables.size(), errors, warnings);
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
        errors.add(relative(file) + ": " + cause);
        SkyzerBeyond.LOGGER.error("[Chronicles] {}: {}", file, cause);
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
            errors.add(relative(dir) + ": " + e.getMessage());
            return List.of();
        }
    }

    // ---------------------------------------------------------------- écriture (aussitôt à jour en mémoire : relire dix mille fichiers arrêterait le serveur)

    public void saveQuest(String chapterId, Quest q) {
        if (!definitions.chapters().containsKey(chapterId)) {
            throw new IllegalStateException("unknown or unreadable chapter: " + chapterId);
        }
        write(questFile(chapterId, q.id()), Quest.CODEC, q);
        Map<String, Quest> quests = new LinkedHashMap<>(definitions.quests());
        Map<String, String> chapterOf = new LinkedHashMap<>(definitions.chapterOfQuest());
        quests.put(q.id(), q);
        String before = chapterOf.put(q.id(), chapterId);
        if (before != null && !before.equals(chapterId)) {
            try {
                Files.deleteIfExists(root.resolve(questFile(before, q.id())));
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
        definitions = new ChronicleDefinitions(definitions.groups(), definitions.chapters(), quests, chapterOf, definitions.rewardTables());
    }

    private static String questFile(String chapter, String quest) {
        return "chapters/" + checked(chapter) + "/quests/" + checked(quest) + ".json";
    }

    public void saveChapter(Chapter c) {
        write("chapters/" + checked(c.id()) + "/chapter.json", Chapter.CODEC, c);
        Map<String, Chapter> chapters = new LinkedHashMap<>(definitions.chapters());
        chapters.put(c.id(), c);
        definitions = new ChronicleDefinitions(definitions.groups(), chapters, definitions.quests(), definitions.chapterOfQuest(),
                definitions.rewardTables());
    }

    public void saveGroups(List<ChapterGroup> groups) {
        write("groups.json", ChapterGroup.LIST, groups);
        Map<String, ChapterGroup> byId = new LinkedHashMap<>();
        groups.forEach(g -> byId.put(g.id(), g));
        definitions = new ChronicleDefinitions(byId, definitions.chapters(), definitions.quests(), definitions.chapterOfQuest(),
                definitions.rewardTables());
    }

    public void saveRewardTable(RewardTable t) {
        write("reward_tables/" + checked(t.id()) + ".json", RewardTable.CODEC, t);
        Map<String, RewardTable> tables = new LinkedHashMap<>(definitions.rewardTables());
        tables.put(t.id(), t);
        tables(tables);
    }

    private void tables(Map<String, RewardTable> tables) {
        definitions = new ChronicleDefinitions(definitions.groups(), definitions.chapters(), definitions.quests(),
                definitions.chapterOfQuest(), tables);
    }

    public void deleteQuest(String questId) {
        String chapter = definitions.chapterOfQuest().get(questId);
        if (chapter == null) {
            throw new IllegalStateException("unknown quest: " + questId);
        }
        trash(questFile(chapter, questId), questId, ".json");
        Map<String, Quest> quests = new LinkedHashMap<>(definitions.quests());
        Map<String, String> chapterOf = new LinkedHashMap<>(definitions.chapterOfQuest());
        quests.remove(questId);
        chapterOf.remove(questId);
        definitions = new ChronicleDefinitions(definitions.groups(), definitions.chapters(), quests, chapterOf, definitions.rewardTables());
    }

    public void deleteChapter(String chapterId) {
        String dir = "chapters/" + checked(chapterId);
        if (broken.stream().anyMatch(b -> b.startsWith(dir + "/"))) {
            throw new IllegalStateException("chapter contains an unreadable file: " + chapterId);
        }
        trash(dir, chapterId, "");
        Map<String, Chapter> chapters = new LinkedHashMap<>(definitions.chapters());
        Map<String, Quest> quests = new LinkedHashMap<>(definitions.quests());
        Map<String, String> chapterOf = new LinkedHashMap<>(definitions.chapterOfQuest());
        chapters.remove(chapterId);
        chapterOf.values().removeIf(chapterId::equals);
        quests.keySet().retainAll(chapterOf.keySet());
        definitions = new ChronicleDefinitions(definitions.groups(), chapters, quests, chapterOf, definitions.rewardTables());
    }

    public void deleteRewardTable(String id) {
        trash("reward_tables/" + checked(id) + ".json", id, ".json");
        Map<String, RewardTable> tables = new LinkedHashMap<>(definitions.rewardTables());
        tables.remove(id);
        tables(tables);
    }

    private static String checked(String id) {
        if (!ChronicleIds.valid(id)) {
            throw new IllegalArgumentException("invalid id: " + id);
        }
        return id;
    }

    private <T> void write(String relative, Codec<T> codec, T value) {
        if (broken.contains(relative)) {
            throw new IllegalStateException("unreadable file, repair it before writing: " + relative);
        }
        try {
            JsonFiles.write(root.resolve(relative), codec, value);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private void trash(String relative, String id, String suffix) {
        if (broken.contains(relative)) {
            throw new IllegalStateException("unreadable file: " + relative);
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

    /** Un élément supprimé depuis l'éditeur. {@code kind} : {@code quest}, {@code chapter} ou {@code table}. */
    public record Trashed(String file, String id, String kind, LocalizedText title, long at, List<Reward> rewards) {}

    private static final Pattern TRASHED = Pattern.compile("([a-z0-9_]{1,48})-(\\d{10,16})(\\.json)?");

    /** Du plus récent au plus ancien ; ce qui n'est plus lisible n'y figure pas. */
    public List<Trashed> trashed(int max) {
        List<Trashed> out = new ArrayList<>();
        for (Path f : list(root.resolve(".trash"), new ArrayList<>())) {
            Matcher m = TRASHED.matcher(f.getFileName().toString());
            if (!m.matches()) {
                continue;
            }
            String name = f.getFileName().toString(), id = m.group(1);
            long at = Long.parseLong(m.group(2));
            if (Files.isDirectory(f)) {
                peek(f.resolve("chapter.json"), Chapter.CODEC).ifPresent(c -> out.add(new Trashed(name, id, "chapter", c.title(), at,
                        files(f.resolve("quests"), new ArrayList<>()).stream().flatMap(q -> peek(q, Quest.CODEC).stream())
                                .flatMap(q -> q.rewards().stream()).toList())));
                continue;
            }
            Optional<Quest> quest = peek(f, Quest.CODEC);
            if (quest.isPresent()) {
                out.add(new Trashed(name, id, "quest", quest.get().title(), at, quest.get().rewards()));
            } else {
                peek(f, RewardTable.CODEC).ifPresent(t -> out.add(new Trashed(name, id, "table", t.title(), at,
                        t.entries().stream().flatMap(e -> e.rewards().stream()).toList())));
            }
        }
        out.sort(Comparator.comparingLong(Trashed::at).reversed());
        return out.size() > max ? List.copyOf(out.subList(0, max)) : out;
    }

    private static <T> Optional<T> peek(Path file, Codec<T> codec) {
        try {
            return codec.parse(JsonOps.INSTANCE, JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8))).result();
        } catch (IOException | RuntimeException e) {
            return Optional.empty();
        }
    }

    /** Remet en place ; une quête rejoint {@code chapter}. L'appelant a vérifié que l'identifiant est libre, puis recharge. */
    public void restore(Trashed t, String chapter) {
        String to = switch (t.kind()) {
            case "chapter" -> "chapters/" + checked(t.id());
            case "table" -> "reward_tables/" + checked(t.id()) + ".json";
            default -> questFile(chapter, t.id());
        };
        try {
            Path target = root.resolve(to);
            if (Files.exists(target)) {
                throw new IllegalStateException("already there: " + to);
            }
            Files.createDirectories(target.getParent());
            Files.move(root.resolve(".trash").resolve(t.file()), target, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Vrai pour un fichier livré avec le mod. */
    public synchronized boolean isExample(String relativePath) {
        if (examples == null) {
            examples = new LinkedHashSet<>();
            try (InputStream in = SkyzerBeyond.class.getResourceAsStream("/defaults/skyzer_beyond/index.txt")) {
                if (in != null) {
                    new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().map(String::strip).forEach(examples::add);
                }
            } catch (IOException e) {
                SkyzerBeyond.LOGGER.warn("[Chronicles] could not read the list of examples", e);
            }
        }
        return examples.contains("chronicles/" + relativePath);
    }
}
