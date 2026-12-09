package fr.eriniumgroup.skyzer.client.web;

import java.util.Locale;

/** Raisons pour lesquelles le navigateur n'a pas pu servir : chacune a un texte traduit. */
public enum WebFailure {
    ABSENT,
    NOT_INITIALIZED,
    CREATE_FAILED,
    LOAD_ERROR,
    NO_READY;

    public String translationKey() {
        return "skyzer_beyond.web.unavailable.reason." + name().toLowerCase(Locale.ROOT);
    }
}
