package fr.eriniumgroup.skyzer.crew;

import fr.eriniumgroup.skyzer.core.text.Texts;
import net.minecraft.network.chat.Component;

/** Issue d'une demande : {@code key} désigne le texte {@code skyzer_beyond.crew.ui.msg.<key>}. */
public record CrewResult(boolean ok, String key) {

    public static CrewResult ok(String key) {
        return new CrewResult(true, key);
    }

    public static CrewResult fail(String key) {
        return new CrewResult(false, key);
    }

    public Component text() {
        return Texts.tr("crew.ui.msg." + key);
    }
}
