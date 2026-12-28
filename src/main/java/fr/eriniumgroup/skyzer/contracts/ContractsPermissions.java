package fr.eriniumgroup.skyzer.contracts;

import fr.eriniumgroup.api.PermissionKey;
import fr.eriniumgroup.api.PermissionKeys;

/** Permissions des Contrats (déclarées pour l'écran des rangs). */
public final class ContractsPermissions {

    public static final PermissionKey<Boolean> REPORT = PermissionKeys.register(PermissionKey.bool(
            "skyzer_beyond.command.skz.contracts.report", false, "Contracts: generator report"));

    public static final PermissionKey<Boolean> REBUILD = PermissionKeys.register(PermissionKey.bool(
            "skyzer_beyond.command.skz.contracts.rebuild", false, "Contracts: reload the configuration and rebuild"));

    public static final PermissionKey<Boolean> MANAGE = PermissionKeys.register(PermissionKey.bool(
            "skyzer_beyond.command.skz.contracts.manage", false, "Contracts: view, replace and reset a player's or a Crew's contracts"));

    private ContractsPermissions() {}

    public static void init() {}
}
