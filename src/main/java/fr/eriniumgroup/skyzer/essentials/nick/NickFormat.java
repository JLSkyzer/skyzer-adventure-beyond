package fr.eriniumgroup.skyzer.essentials.nick;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;
import java.util.regex.Pattern;

/** Analyse d'un pseudo d'affichage : codes &0-&f (couleurs), &l &o &n &m &k &r (styles), texte [A-Za-z0-9_]{3,16}. */
public final class NickFormat {

    public static final String INVALID = "skyzer_beyond.essentials.nick.invalid";
    private static final Pattern VISIBLE = Pattern.compile("[A-Za-z0-9_]{3,16}");

    public record Result(Optional<Component> component, String plain, @Nullable String errorKey) {}

    private NickFormat() {}

    public static Result parse(String raw, boolean allowColor, boolean allowFormat) {
        MutableComponent out = Component.empty();
        StringBuilder plain = new StringBuilder(), run = new StringBuilder();
        Style style = Style.EMPTY;
        for (int i = 0; i < raw.length(); i++) {
            char ch = raw.charAt(i);
            if (ch == '&' && i + 1 < raw.length()) {
                ChatFormatting f = ChatFormatting.getByCode(Character.toLowerCase(raw.charAt(i + 1)));
                boolean color = f != null && f.isColor();
                boolean fmt = f != null && (f.isFormat());
                if ((color && allowColor) || (fmt && allowFormat)) {
                    if (run.length() > 0) {
                        out.append(Component.literal(run.toString()).withStyle(style));
                        run.setLength(0);
                    }
                    style = f == ChatFormatting.RESET ? Style.EMPTY : style.applyFormat(f);
                    i++;
                    continue;
                }
            }
            plain.append(ch);
            run.append(ch);
        }
        if (run.length() > 0) {
            out.append(Component.literal(run.toString()).withStyle(style));
        }
        String p = plain.toString();
        if (!VISIBLE.matcher(p).matches()) {
            return new Result(Optional.empty(), p, INVALID);
        }
        return new Result(Optional.of(out), p, null);
    }
}
