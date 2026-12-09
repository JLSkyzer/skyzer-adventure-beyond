package fr.eriniumgroup.skyzer.schem;

import java.io.IOException;

/** Fichier {@code .schem} illisible : le message nomme le champ fautif. */
public final class SchemFormatException extends IOException {

    public SchemFormatException(String message) {
        super(message);
    }

    public SchemFormatException(String message, Throwable cause) {
        super(message, cause);
    }
}
