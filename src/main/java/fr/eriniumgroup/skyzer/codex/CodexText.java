package fr.eriniumgroup.skyzer.codex;

import fr.eriniumgroup.skyzer.chronicles.model.LocalizedText;
import net.minecraft.network.chat.Component;

import java.util.function.Supplier;

/** Textes des données du Codex dans le code commun : clé traduite par le client, ou texte de la langue fournie. */
public final class CodexText {

    private static volatile Supplier<String> locale = () -> "en_us";

    private CodexText() {}

    /** Posé par le client (langue choisie). */
    public static void setClientLocale(Supplier<String> supplier) {
        locale = supplier;
    }

    public static Component of(LocalizedText text) {
        return text.toComponent(locale.get());
    }
}
