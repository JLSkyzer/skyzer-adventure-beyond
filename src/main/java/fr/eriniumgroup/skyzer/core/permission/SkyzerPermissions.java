package fr.eriniumgroup.skyzer.core.permission;

import fr.eriniumgroup.api.PermissionKey;
import fr.eriniumgroup.api.PermissionKeys;

/** Clés de permission du mod ; chaque système y ajoute les siennes. */
public final class SkyzerPermissions {

    public static final PermissionKey<Boolean> STAFF = PermissionKeys.register(
            PermissionKey.bool("skyzer_beyond.staff", false, "Skyzer Adventure Beyond staff"));

    public static final PermissionKey<Boolean> SCEAU_BYPASS_IP_LIMIT = PermissionKeys.register(
            PermissionKey.bool("skyzer_beyond.sceau.bypass_ip_limit", false, "Sceau: ignore the limit of accounts per IP"));

    public static final PermissionKey<Boolean> BALTOP_HIDDEN = PermissionKeys.register(
            PermissionKey.bool("skyzer_beyond.economy.baltop_hidden", false, "Hidden from /baltop and the Pantheon"));

    private SkyzerPermissions() {}

    /** Force le chargement de la classe (enregistrement des clés). */
    public static void init() {}
}
