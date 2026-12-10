package fr.eriniumgroup.skyzer.vigie.logic;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.List;
import java.util.Optional;

/** Réglages d'une Vigie (conservés dans le bloc et dans l'objet démonté). */
public record VigieSettings(List<Condition> conditions, Combinator combinator, OutputMode mode,
                            Optional<WatchedItem> analogItem, long analogMin, long analogMax, int intervalTicks) {

    /** Bornes absolues, quelles que soient les valeurs de la configuration (données forgées ou anciennes). */
    public static final int HARD_MAX_CONDITIONS = 16;
    public static final int MAX_INTERVAL_TICKS = 1200;
    public static final int DEFAULT_INTERVAL_TICKS = 20;

    private static final String ERROR = "skyzer_beyond.vigie.ui.error.";

    public static final Codec<VigieSettings> CODEC = RecordCodecBuilder.create(i -> i.group(
            Condition.CODEC.listOf().fieldOf("conditions").forGetter(VigieSettings::conditions),
            Combinator.CODEC.fieldOf("combinator").forGetter(VigieSettings::combinator),
            OutputMode.CODEC.fieldOf("mode").forGetter(VigieSettings::mode),
            WatchedItem.CODEC.optionalFieldOf("analogItem").forGetter(VigieSettings::analogItem),
            Codec.LONG.fieldOf("analogMin").forGetter(VigieSettings::analogMin),
            Codec.LONG.fieldOf("analogMax").forGetter(VigieSettings::analogMax),
            Codec.INT.fieldOf("intervalTicks").forGetter(VigieSettings::intervalTicks)
    ).apply(i, VigieSettings::new));

    public VigieSettings {
        conditions = List.copyOf(conditions);
    }

    /** Aucune condition : la Vigie n'émet rien tant qu'elle n'est pas réglée. */
    public static VigieSettings defaults() {
        return new VigieSettings(List.of(), Combinator.AND, OutputMode.BINARY, Optional.empty(), 0, 1000,
                DEFAULT_INTERVAL_TICKS);
    }

    public VigieSettings withInterval(int ticks) {
        return new VigieSettings(conditions, combinator, mode, analogItem, analogMin, analogMax, ticks);
    }

    /** Clé du premier défaut, ou vide : un réglage refusé l'est en entier. */
    public Optional<String> validate(int maxConditions, int minIntervalTicks) {
        if (conditions.size() > Math.min(maxConditions, HARD_MAX_CONDITIONS)) {
            return Optional.of(ERROR + "too_many");
        }
        if (conditions.isEmpty() && mode != OutputMode.ANALOG) {
            return Optional.of(ERROR + "empty");
        }
        for (Condition c : conditions) {
            if (c.threshold() < 0) {
                return Optional.of(ERROR + "negative");
            }
            if (!c.item().nbtFits()) {
                return Optional.of(ERROR + "nbt_too_big");
            }
        }
        if (analogMin < 0 || analogMax < 0) {
            return Optional.of(ERROR + "negative");
        }
        if (intervalTicks < minIntervalTicks || intervalTicks > MAX_INTERVAL_TICKS) {
            return Optional.of(ERROR + "interval");
        }
        if (analogItem.isPresent() && !analogItem.get().nbtFits()) {
            return Optional.of(ERROR + "nbt_too_big");
        }
        if (mode == OutputMode.ANALOG) {
            if (analogItem.isEmpty()) {
                return Optional.of(ERROR + "analog_item");
            }
            if (analogMin >= analogMax) {
                return Optional.of(ERROR + "bounds");
            }
        }
        return Optional.empty();
    }

    /**
     * Vrai si des réglages relus d'un bloc ou d'un objet restent dans les bornes absolues. La configuration n'entre pas
     * en compte : l'abaisser n'efface aucune Vigie existante.
     */
    public boolean withinHardLimits() {
        return conditions.size() <= HARD_MAX_CONDITIONS
                && intervalTicks >= 1 && intervalTicks <= MAX_INTERVAL_TICKS
                && conditions.stream().allMatch(c -> c.threshold() >= 0 && c.item().nbtFits())
                && analogItem.map(WatchedItem::nbtFits).orElse(true);
    }
}
