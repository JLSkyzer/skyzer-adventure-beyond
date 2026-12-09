package fr.eriniumgroup.skyzer.core.text;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** Textes visibles : toujours une clé traduite ({@code skyzer_beyond.<clé>}) présente dans les deux langues. */
public final class Texts {

    private Texts() {}

    public static MutableComponent tr(String key, Object... args) {
        return Component.translatable("skyzer_beyond." + key, args);
    }
}
