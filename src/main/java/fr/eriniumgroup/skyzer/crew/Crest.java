package fr.eriniumgroup.skyzer.crew;

import net.minecraft.nbt.CompoundTag;

import java.util.List;
import java.util.regex.Pattern;

/**
 * Blason : une forme, un motif et deux couleurs libres ({@code 0xRRGGBB}). Les dessins viennent du mod ou du dossier
 * {@code config/skyzer_beyond/crests/} du serveur, jamais d'un joueur. Un nom dont le dessin a été retiré est gardé : il
 * reprend sa place si le fichier revient ({@link fr.eriniumgroup.skyzer.crew.crest.CrestLibrary}).
 */
public record Crest(String shape, String pattern, int primary, int secondary) {

    // avant DEFAULT, dont la construction s'en sert
    private static final Pattern NAME = Pattern.compile("[a-z0-9_]{1,32}");
    /** Clarté minimale d'une couleur écrite sur le fond sombre du chat et de la carte. */
    private static final double MIN_LUMA = 0.5;

    public static final String DEFAULT_SHAPE = "hexagon";
    public static final String NO_PATTERN = "plain";
    /** Couleurs proposées ; un joueur peut en prendre une autre. */
    public static final List<Integer> COLORS = List.of(0xFF7A45, 0xFBBF24, 0xA3E635, 0x34D399, 0x3EE6C4, 0x38BDF8,
            0x818CF8, 0xC084FC, 0xF472B6, 0xF87171, 0xE8EEFC, 0x94A3B8);
    public static final Crest DEFAULT = new Crest(DEFAULT_SHAPE, "chevron", COLORS.get(0), COLORS.get(4));

    public Crest {
        shape = validName(shape) ? shape : DEFAULT_SHAPE;
        pattern = validName(pattern) ? pattern : NO_PATTERN;
        primary &= 0xFFFFFF;
        secondary &= 0xFFFFFF;
    }

    public static boolean validName(String s) {
        return s != null && NAME.matcher(s).matches();
    }

    /** La couleur principale, éclaircie s'il le faut pour rester lisible : texte du chat, carte, frontières. */
    public int textColor() {
        return readable(primary);
    }

    static int readable(int rgb) {
        int r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
        double luma = (0.299 * r + 0.587 * g + 0.114 * b) / 255;
        if (luma >= MIN_LUMA) {
            return rgb & 0xFFFFFF;
        }
        double t = (MIN_LUMA - luma) / (1 - luma); // mélange avec du blanc, juste ce qu'il faut
        return (int) Math.ceil(r + (255 - r) * t) << 16 | (int) Math.ceil(g + (255 - g) * t) << 8 | (int) Math.ceil(b + (255 - b) * t);
    }

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putString("shape", shape);
        t.putString("pattern", pattern);
        t.putInt("color1", primary);
        t.putInt("color2", secondary);
        return t;
    }

    public static Crest load(CompoundTag t) {
        return new Crest(t.getString("shape"), t.getString("pattern"), color(t, "color1", "primary"), color(t, "color2", "secondary"));
    }

    /** Avant le 26/12/2026 une couleur était un rang dans {@link #COLORS}. */
    private static int color(CompoundTag t, String key, String formerRank) {
        if (t.contains(key)) {
            return t.getInt(key);
        }
        int i = t.getInt(formerRank);
        return COLORS.get(i >= 0 && i < COLORS.size() ? i : 0);
    }
}
