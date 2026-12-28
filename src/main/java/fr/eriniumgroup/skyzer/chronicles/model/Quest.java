package fr.eriniumgroup.skyzer.chronicles.model;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fr.eriniumgroup.skyzer.chronicles.objective.Objective;
import fr.eriniumgroup.skyzer.chronicles.objective.ObjectiveCodecs;
import fr.eriniumgroup.skyzer.economy.reward.Reward;

import java.util.List;

/**
 * Une quête telle qu'écrite dans {@code chapters/<chapitre>/quests/<id>.json}. Un brouillon ({@code draft}) n'existe que pour
 * l'éditeur : aucun joueur ne le voit ni ne le fait avancer.
 */
public record Quest(String id, LocalizedText title, LocalizedText description, QuestIcon icon, QuestShape shape, float size,
                    String color, String borderColor, double x, double y, Dependencies dependencies,
                    boolean hiddenUntilUnlocked, boolean optional, boolean repeatable, long repeatCooldownSeconds,
                    int setsAct, boolean draft, List<Objective> objectives, List<Reward> rewards, int revision) {

    public static final String DEFAULT_COLOR = "#1D9E75";
    public static final String DEFAULT_BORDER = "#ff7a45";
    public static final long MAX_COOLDOWN = 31_536_000L;
    /** Délai appliqué au minimum à une quête répétable : sans lui, ses récompenses seraient sans fin. */
    public static final long MIN_REPEAT_COOLDOWN = 60L;
    public static final int MAX_OBJECTIVES = 16;
    public static final int MAX_REWARDS = 16;

    public Quest {
        objectives = List.copyOf(objectives);
        rewards = List.copyOf(rewards);
    }

    /** Un groupe de codec a au plus 16 champs : apparence et règles sont lues à part, au même niveau du JSON. */
    private record Style(QuestShape shape, float size, String color, String borderColor, double x, double y) {}

    private record Flags(Dependencies dependencies, boolean hidden, boolean optional, boolean repeatable, long cooldown,
                         int setsAct, boolean draft) {}

    private static final Codec<Float> SIZE = Codec.FLOAT.comapFlatMap(v -> v >= 0.5f && v <= 3f ? DataResult.success(v)
            : DataResult.error(() -> "size out of range: " + v), v -> v);

    private static final MapCodec<Style> STYLE = RecordCodecBuilder.mapCodec(i -> i.group(
            ChronicleCodecs.def(QuestShape.CODEC, "shape", QuestShape.SQUARE).forGetter(Style::shape),
            ChronicleCodecs.def(SIZE, "size", 1f).forGetter(Style::size),
            ChronicleCodecs.def(ChronicleCodecs.COLOR_CODEC, "color", DEFAULT_COLOR).forGetter(Style::color),
            ChronicleCodecs.def(ChronicleCodecs.COLOR_CODEC, "border_color", DEFAULT_BORDER).forGetter(Style::borderColor),
            ChronicleCodecs.coordinate().fieldOf("x").forGetter(Style::x),
            ChronicleCodecs.coordinate().fieldOf("y").forGetter(Style::y)).apply(i, Style::new));

    private static final MapCodec<Flags> FLAGS = RecordCodecBuilder.mapCodec(i -> i.group(
            ChronicleCodecs.def(Dependencies.CODEC, "dependencies", Dependencies.NONE).forGetter(Flags::dependencies),
            ChronicleCodecs.def(Codec.BOOL, "hidden_until_unlocked", false).forGetter(Flags::hidden),
            ChronicleCodecs.def(Codec.BOOL, "optional", false).forGetter(Flags::optional),
            ChronicleCodecs.def(Codec.BOOL, "repeatable", false).forGetter(Flags::repeatable),
            ChronicleCodecs.def(ChronicleCodecs.longRange(0, MAX_COOLDOWN), "repeat_cooldown_seconds", 0L)
                    .forGetter(Flags::cooldown),
            ChronicleCodecs.def(Codec.intRange(0, 3), "sets_act", 0).forGetter(Flags::setsAct),
            ChronicleCodecs.def(Codec.BOOL, "draft", false).forGetter(Flags::draft)).apply(i, Flags::new));

    public static final Codec<Quest> CODEC = RecordCodecBuilder.<Quest>mapCodec(i -> i.group(
            ChronicleCodecs.ID.fieldOf("id").forGetter(Quest::id),
            LocalizedText.CODEC.fieldOf("title").forGetter(Quest::title),
            LocalizedText.CODEC.fieldOf("description").forGetter(Quest::description),
            QuestIcon.CODEC.fieldOf("icon").forGetter(Quest::icon),
            STYLE.forGetter((Quest q) -> new Style(q.shape(), q.size(), q.color(), q.borderColor(), q.x(), q.y())),
            FLAGS.forGetter((Quest q) -> new Flags(q.dependencies(), q.hiddenUntilUnlocked(), q.optional(), q.repeatable(),
                    q.repeatCooldownSeconds(), q.setsAct(), q.draft())),
            ChronicleCodecs.list(ObjectiveCodecs.CODEC, 1, MAX_OBJECTIVES).fieldOf("objectives").forGetter(Quest::objectives),
            ChronicleCodecs.def(ChronicleCodecs.list(Reward.CODEC, 0, MAX_REWARDS), "rewards", List.<Reward>of())
                    .forGetter(Quest::rewards),
            ChronicleCodecs.def(Codec.intRange(0, Integer.MAX_VALUE), "revision", 0).forGetter(Quest::revision)
    ).apply(i, (id, title, desc, icon, s, f, objectives, rewards, revision) -> new Quest(id, title, desc, icon, s.shape(),
            s.size(), s.color(), s.borderColor(), s.x(), s.y(), f.dependencies(), f.hidden(), f.optional(), f.repeatable(),
            f.cooldown(), f.setsAct(), f.draft(), objectives, rewards, revision))).codec();

    public long effectiveCooldownSeconds() {
        return Math.max(MIN_REPEAT_COOLDOWN, repeatCooldownSeconds);
    }

    public Quest withObjectives(List<Objective> o) {
        return new Quest(id, title, description, icon, shape, size, color, borderColor, x, y, dependencies,
                hiddenUntilUnlocked, optional, repeatable, repeatCooldownSeconds, setsAct, draft, o, rewards, revision);
    }

    public Quest withRevision(int r) {
        return new Quest(id, title, description, icon, shape, size, color, borderColor, x, y, dependencies,
                hiddenUntilUnlocked, optional, repeatable, repeatCooldownSeconds, setsAct, draft, objectives, rewards, r);
    }

    public Quest withPosition(double nx, double ny) {
        return new Quest(id, title, description, icon, shape, size, color, borderColor, nx, ny, dependencies,
                hiddenUntilUnlocked, optional, repeatable, repeatCooldownSeconds, setsAct, draft, objectives, rewards, revision);
    }

    public Quest withDependencies(Dependencies d) {
        return new Quest(id, title, description, icon, shape, size, color, borderColor, x, y, d,
                hiddenUntilUnlocked, optional, repeatable, repeatCooldownSeconds, setsAct, draft, objectives, rewards, revision);
    }

    public Quest withDraft(boolean d) {
        return new Quest(id, title, description, icon, shape, size, color, borderColor, x, y, dependencies,
                hiddenUntilUnlocked, optional, repeatable, repeatCooldownSeconds, setsAct, d, objectives, rewards, revision);
    }

    public Quest withId(String other) {
        return new Quest(other, title, description, icon, shape, size, color, borderColor, x, y, dependencies,
                hiddenUntilUnlocked, optional, repeatable, repeatCooldownSeconds, setsAct, draft, objectives, rewards, revision);
    }
}
