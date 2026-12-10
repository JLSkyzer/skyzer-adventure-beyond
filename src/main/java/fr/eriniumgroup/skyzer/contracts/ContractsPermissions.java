package fr.eriniumgroup.skyzer.contracts;

import fr.eriniumgroup.api.PermissionKey;
import fr.eriniumgroup.api.PermissionKeys;

/** Permissions des Contrats (déclarées pour l'écran des rangs). */
public final class ContractsPermissions {

    public static final PermissionKey<Boolean> REPORT = PermissionKeys.register(PermissionKey.bool(
            "skyzer_beyond.command.skz.contracts.report", false, "Contrats : rapport du générateur"));

    public static final PermissionKey<Boolean> REBUILD = PermissionKeys.register(PermissionKey.bool(
            "skyzer_beyond.command.skz.contracts.rebuild", false, "Contrats : relire la configuration et reconstruire"));

    private ContractsPermissions() {}

    public static void init() {}
}
