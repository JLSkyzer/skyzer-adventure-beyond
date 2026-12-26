package fr.eriniumgroup.skyzer.domain;

import fr.eriniumgroup.skyzer.core.text.Texts;
import net.minecraft.network.chat.MutableComponent;

/** Réponse à une demande ; {@code key} désigne le texte {@code domain.ui.msg.<key>}. */
public record DomainResult(boolean ok, String key, Object... args) {

    public static DomainResult ok(String key, Object... args) {
        return new DomainResult(true, key, args);
    }

    public static DomainResult fail(String key, Object... args) {
        return new DomainResult(false, key, args);
    }

    public MutableComponent text() {
        return Texts.tr("domain.ui.msg." + key, args);
    }
}
