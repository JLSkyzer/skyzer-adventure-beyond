package fr.eriniumgroup.skyzer.core.permission;

import fr.eriniumgroup.api.PermissionKey;
import fr.eriniumgroup.api.PermissionKeys;

/** Clés de permission du mod ; chaque système y ajoute les siennes. */
public final class SkyzerPermissions {

    public static final PermissionKey<Boolean> STAFF = PermissionKeys.register(
            PermissionKey.bool("skyzer_beyond.staff", false, "Staff de Skyzer Adventure Beyond"));

    private SkyzerPermissions() {}

    /** Force le chargement de la classe (enregistrement des clés). */
    public static void init() {}
}
