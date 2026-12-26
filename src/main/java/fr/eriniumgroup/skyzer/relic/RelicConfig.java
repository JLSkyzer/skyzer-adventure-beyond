package fr.eriniumgroup.skyzer.relic;

import net.minecraftforge.common.ForgeConfigSpec;

import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;

/** Réglages serveur des reliques (section {@code [relic]}), synchronisés au client. */
public final class RelicConfig {

    public static ForgeConfigSpec.BooleanValue ENABLED;
    private static final Map<RelicType, ForgeConfigSpec.BooleanValue> EACH = new EnumMap<>(RelicType.class);
    private static final Map<String, ForgeConfigSpec.DoubleValue> VALUES = new LinkedHashMap<>();

    private RelicConfig() {}

    public static void define(ForgeConfigSpec.Builder b) {
        b.push("relic");
        ENABLED = b.comment("Turns off the effect of all relics without unequipping them.").define("enabled", true);
        for (RelicType type : RelicType.values()) {
            b.push(type.id());
            EACH.put(type, b.define("enabled", true));
            for (RelicType.Value v : type.defs()) {
                VALUES.put(type.id() + "." + v.name(), b.comment("The maximum of the range is the cap.")
                        .defineInRange(v.name(), v.def(), v.min(), v.max()));
            }
            b.pop();
        }
        b.pop();
    }

    /** Faux aussi tant que la configuration n'est pas chargée. */
    public static boolean enabled(RelicType type) {
        try {
            return ENABLED.get() && EACH.get(type).get();
        } catch (IllegalStateException e) {
            return false;
        }
    }

    public static double value(RelicType type, String name) {
        ForgeConfigSpec.DoubleValue v = VALUES.get(type.id() + "." + name);
        try {
            return v.get();
        } catch (IllegalStateException e) {
            return v.getDefault();
        }
    }

    public static ForgeConfigSpec.BooleanValue toggle(RelicType type) {
        return EACH.get(type);
    }
}
