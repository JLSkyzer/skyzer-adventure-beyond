package fr.eriniumgroup.skyzer.chronicles.model;

import java.util.regex.Pattern;

/** Identifiants des chapitres, quêtes, groupes et tables (aussi noms de fichiers : rien d'autre n'est permis). */
public final class ChronicleIds {

    public static final Pattern ID = Pattern.compile("[a-z0-9_]{1,48}");
    public static final int MAX_TITLE = 96;
    public static final int MAX_DESCRIPTION = 2000;

    private ChronicleIds() {}

    public static boolean valid(String id) {
        return id != null && ID.matcher(id).matches();
    }
}
