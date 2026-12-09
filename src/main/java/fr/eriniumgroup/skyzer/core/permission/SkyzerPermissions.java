package fr.eriniumgroup.skyzer.core.permission;

import fr.eriniumgroup.api.PermissionKey;
import fr.eriniumgroup.api.PermissionKeys;

/** Clés de permission du mod ; chaque système y ajoute les siennes. */
public final class SkyzerPermissions {

    public static final PermissionKey<Boolean> STAFF = PermissionKeys.register(
            PermissionKey.bool("skyzer_beyond.staff", false, "Staff de Skyzer Adventure Beyond"));

    public static final PermissionKey<Boolean> SCEAU_BYPASS_IP_LIMIT = PermissionKeys.register(
            PermissionKey.bool("skyzer_beyond.sceau.bypass_ip_limit", false, "Sceau : ignorer la limite de comptes par IP"));

    public static final PermissionKey<Boolean> BALTOP_HIDDEN = PermissionKeys.register(
            PermissionKey.bool("skyzer_beyond.economy.baltop_hidden", false, "Exclu de /baltop et du Panthéon"));

    private SkyzerPermissions() {}

    /** Force le chargement de la classe (enregistrement des clés). */
    public static void init() {}
}
