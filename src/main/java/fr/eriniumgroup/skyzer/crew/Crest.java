package fr.eriniumgroup.skyzer.crew;

import net.minecraft.nbt.CompoundTag;

import java.util.List;

/** Blason : une forme, un motif et deux couleurs pris dans des listes fournies, jamais d'image de joueur. */
public record Crest(String shape, String pattern, int primary, int secondary) {

    public static final List<String> SHAPES = List.of("hexagon", "diamond", "shield", "circle", "tower", "star");
    public static final List<String> PATTERNS = List.of("plain", "chevron", "band", "cross", "split", "gear", "leaf", "comet");
    /** Couleurs lisibles sur le fond sombre du chat et de la carte. */
    public static final List<Integer> COLORS = List.of(0xFF7A45, 0xFBBF24, 0xA3E635, 0x34D399, 0x3EE6C4, 0x38BDF8,
            0x818CF8, 0xC084FC, 0xF472B6, 0xF87171, 0xE8EEFC, 0x94A3B8);

    public static final Crest DEFAULT = new Crest("hexagon", "chevron", 0, 4);

    public Crest {
        shape = SHAPES.contains(shape) ? shape : "hexagon";
        pattern = PATTERNS.contains(pattern) ? pattern : "plain";
        primary = primary >= 0 && primary < COLORS.size() ? primary : 0;
        secondary = secondary >= 0 && secondary < COLORS.size() ? secondary : 0;
    }

    public int primaryRgb() {
        return COLORS.get(primary);
    }

    public int secondaryRgb() {
        return COLORS.get(secondary);
    }

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putString("shape", shape);
        t.putString("pattern", pattern);
        t.putInt("primary", primary);
        t.putInt("secondary", secondary);
        return t;
    }

    public static Crest load(CompoundTag t) {
        return new Crest(t.getString("shape"), t.getString("pattern"), t.getInt("primary"), t.getInt("secondary"));
    }
}
