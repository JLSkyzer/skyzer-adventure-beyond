package fr.eriniumgroup.skyzer.world.fauna;

import net.minecraftforge.common.ForgeConfigSpec;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/** Réglages serveur de la faune (section {@code [fauna]}). */
public final class FaunaConfig {

    /** Créatures réglables une à une. */
    public static final List<String> CREATURES =
            List.of("sap_grazer", "brass_beetle", "star_moth", "rupture_wraith", "crystal_prowler", "cog_mite");

    public record Creature(ForgeConfigSpec.BooleanValue enabled, ForgeConfigSpec.DoubleValue spawnChance) {
    }

    public static ForgeConfigSpec.BooleanValue ENABLED;
    public static ForgeConfigSpec.IntValue REGROW_TICKS;
    public static ForgeConfigSpec.IntValue SHED_TICKS;
    public static ForgeConfigSpec.IntValue DUST_COOLDOWN_TICKS;
    private static final Map<String, Creature> BY_ID = new LinkedHashMap<>();

    private FaunaConfig() {}

    public static void define(ForgeConfigSpec.Builder b) {
        b.push("fauna");
        ENABLED = b.comment("Apparition naturelle de la faune (en plus de l'interrupteur fauna.enabled de skyzer_beyond-world.toml).")
                .define("enabled", true);
        REGROW_TICKS = b.comment("Repousse de la toison du Brouteur de Sève.")
                .defineInRange("sap_grazer_regrowTicks", 6_000, 20, 1_728_000);
        SHED_TICKS = b.comment("Intervalle moyen (± 20 %) entre deux mues du Scarabée d'airain.")
                .defineInRange("brass_beetle_shedTicks", 12_000, 20, 1_728_000);
        DUST_COOLDOWN_TICKS = b.comment("Délai avant de recueillir à nouveau la poussière d'une Phalène.")
                .defineInRange("star_moth_dustCooldownTicks", 6_000, 20, 1_728_000);
        for (String id : CREATURES) {
            b.push(id);
            BY_ID.put(id, new Creature(b.define("enabled", true),
                    b.comment("Part des tentatives d'apparition acceptées.").defineInRange("spawnChance", 1.0, 0.0, 1.0)));
            b.pop();
        }
        b.pop();
    }

    /** Valeur de configuration, ou {@code fallback} tant que la configuration serveur n'est pas chargée. */
    public static <T> T read(Supplier<T> value, T fallback) {
        try {
            return value.get();
        } catch (IllegalStateException | NullPointerException e) {
            return fallback;
        }
    }

    /** Une apparition de cette créature est-elle permise par la configuration (tirage compris) ? */
    public static boolean allows(String id, double roll) {
        Creature c = BY_ID.get(id);
        return c != null && read(ENABLED, false) && read(c.enabled(), false)
                && FaunaSpawnRules.passesChance(read(c.spawnChance(), 0.0), roll);
    }
}
