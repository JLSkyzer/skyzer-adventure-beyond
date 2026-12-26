package fr.eriniumgroup.skyzer.codex;

import fr.eriniumgroup.api.PermissionKey;
import fr.eriniumgroup.api.PermissionKeys;

/** Permissions du Codex et de la récompense de connexion (déclarées pour l'écran des rangs). */
public final class CodexPermissions {

    public static final PermissionKey<Boolean> DAILY = PermissionKeys.register(PermissionKey.bool(
            "skyzer_beyond.command.daily", true, "Daily login reward: /daily"));
    public static final PermissionKey<Boolean> GIVE = PermissionKeys.register(PermissionKey.bool(
            "skyzer_beyond.command.skz.codex.give", false, "Codex: give a fragment"));
    public static final PermissionKey<Boolean> RESET = PermissionKeys.register(PermissionKey.bool(
            "skyzer_beyond.command.skz.codex.reset", false, "Codex: forget what a player has read"));
    public static final PermissionKey<Boolean> RELOAD = PermissionKeys.register(PermissionKey.bool(
            "skyzer_beyond.command.skz.codex.reload", false, "Codex: reload collections, loot and daily rewards"));
    public static final PermissionKey<Boolean> SETLAST = PermissionKeys.register(PermissionKey.bool(
            "skyzer_beyond.command.skz.daily.setlast", false, "Daily reward: move the last claim (testing)"));

    private CodexPermissions() {}

    public static void init() {}
}
