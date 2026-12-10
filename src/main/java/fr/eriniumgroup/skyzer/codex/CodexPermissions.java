package fr.eriniumgroup.skyzer.codex;

import fr.eriniumgroup.api.PermissionKey;
import fr.eriniumgroup.api.PermissionKeys;

/** Permissions du Codex et de la récompense de connexion (déclarées pour l'écran des rangs). */
public final class CodexPermissions {

    public static final PermissionKey<Boolean> DAILY = PermissionKeys.register(PermissionKey.bool(
            "skyzer_beyond.command.daily", true, "Récompense de connexion : /daily"));
    public static final PermissionKey<Boolean> GIVE = PermissionKeys.register(PermissionKey.bool(
            "skyzer_beyond.command.skz.codex.give", false, "Codex : donner un fragment"));
    public static final PermissionKey<Boolean> RESET = PermissionKeys.register(PermissionKey.bool(
            "skyzer_beyond.command.skz.codex.reset", false, "Codex : oublier les lectures d'un joueur"));
    public static final PermissionKey<Boolean> RELOAD = PermissionKeys.register(PermissionKey.bool(
            "skyzer_beyond.command.skz.codex.reload", false, "Codex : relire collections, butin et connexion"));
    public static final PermissionKey<Boolean> SETLAST = PermissionKeys.register(PermissionKey.bool(
            "skyzer_beyond.command.skz.daily.setlast", false, "Connexion : déplacer la dernière réclamation (essais)"));

    private CodexPermissions() {}

    public static void init() {}
}
