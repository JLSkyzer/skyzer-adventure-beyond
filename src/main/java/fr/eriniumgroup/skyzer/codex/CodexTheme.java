package fr.eriniumgroup.skyzer.codex;

import java.util.Locale;
import java.util.Optional;

/** Thème d'une collection : choisit l'apparence du fragment (prédicat de modèle 0, 0,25, 0,5, 0,75). */
public enum CodexTheme {
    SEVE, ENGRENAGE, ETOILES, NEUTRE;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public float predicate() {
        return ordinal() * 0.25f;
    }

    public static Optional<CodexTheme> byId(String id) {
        for (CodexTheme t : values()) {
            if (t.id().equals(id)) {
                return Optional.of(t);
            }
        }
        return Optional.empty();
    }
}
