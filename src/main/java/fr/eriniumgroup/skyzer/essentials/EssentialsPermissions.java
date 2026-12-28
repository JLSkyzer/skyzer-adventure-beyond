package fr.eriniumgroup.skyzer.essentials;

import fr.eriniumgroup.api.PermissionKey;
import fr.eriniumgroup.api.PermissionKeys;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Clés de permission typées d'essentials (visibles dans /rank). */
public final class EssentialsPermissions {

    public static final PermissionKey<Integer> HOME_MAX = PermissionKeys.register(PermissionKey.integer("skyzer_beyond.home.max", 3, "Number of homes"));
    public static final PermissionKey<Integer> TELEPORT_WARMUP = PermissionKeys.register(PermissionKey.integer("skyzer_beyond.teleport.warmup", -1, "Teleport delay in seconds (-1: configuration)"));
    public static final PermissionKey<Boolean> BYPASS_WARMUP = PermissionKeys.register(PermissionKey.bool("skyzer_beyond.teleport.bypass_warmup", false, "Instant teleport"));
    public static final PermissionKey<Boolean> BYPASS_COOLDOWN = PermissionKeys.register(PermissionKey.bool("skyzer_beyond.teleport.bypass_cooldown", false, "No cooldown"));
    public static final PermissionKey<Integer> NEAR_RADIUS = PermissionKeys.register(PermissionKey.integer("skyzer_beyond.near.radius", 200, "Radius of /near"));
    public static final PermissionKey<Boolean> NICK_COLOR = PermissionKeys.register(PermissionKey.bool("skyzer_beyond.nick.color", false, "Colors in /nick"));
    public static final PermissionKey<Boolean> NICK_FORMAT = PermissionKeys.register(PermissionKey.bool("skyzer_beyond.nick.format", false, "Styles in /nick"));
    public static final PermissionKey<Boolean> NICK_OTHERS = PermissionKeys.register(PermissionKey.bool("skyzer_beyond.nick.others", false, "/nick on another player"));
    public static final PermissionKey<Boolean> SEEN_IP = PermissionKeys.register(PermissionKey.bool("skyzer_beyond.seen.ip", false, "See the IP in /seen"));
    public static final PermissionKey<Boolean> INVSEE_MODIFY = PermissionKeys.register(PermissionKey.bool("skyzer_beyond.invsee.modify", false, "Edit the inspected inventory"));
    public static final PermissionKey<Boolean> ECSEE_MODIFY = PermissionKeys.register(PermissionKey.bool("skyzer_beyond.ecsee.modify", false, "Edit the inspected ender chest"));
    public static final PermissionKey<Boolean> VANISH_SEE = PermissionKeys.register(PermissionKey.bool("skyzer_beyond.vanish.see", false, "See vanished players"));
    public static final PermissionKey<Boolean> SANCTIONS_EXEMPT = PermissionKeys.register(PermissionKey.bool("skyzer_beyond.sanctions.exempt", false, "Cannot be sanctioned"));
    public static final PermissionKey<Boolean> SUDO_EXEMPT = PermissionKeys.register(PermissionKey.bool("skyzer_beyond.sudo.exempt", false, "Protected from /sudo"));

    /** Commandes à délai propre : {@code skyzer_beyond.teleport.cooldown.<cmd>} (-1 : configuration). */
    public static final List<String> COOLDOWN_COMMANDS = List.of("home", "spawn", "warp", "tpa", "tpahere", "back", "rtp");
    private static final Map<String, PermissionKey<Integer>> COOLDOWNS = new ConcurrentHashMap<>();
    private static final Map<String, PermissionKey<Boolean>> KITS = new ConcurrentHashMap<>();
    private static final Map<String, PermissionKey<Boolean>> WARPS = new ConcurrentHashMap<>();

    static {
        for (String c : COOLDOWN_COMMANDS) {
            COOLDOWNS.put(c, PermissionKeys.register(PermissionKey.integer("skyzer_beyond.teleport.cooldown." + c, -1, "Cooldown of /" + c + " in seconds (-1: configuration)")));
        }
    }

    private EssentialsPermissions() {}

    public static PermissionKey<Integer> cooldown(String cmd) {
        PermissionKey<Integer> k = COOLDOWNS.get(cmd);
        if (k == null) {
            throw new IllegalArgumentException("command without its own cooldown: " + cmd);
        }
        return k;
    }

    public static PermissionKey<Boolean> kit(String id, boolean def) {
        return KITS.computeIfAbsent(id, k -> PermissionKeys.register(PermissionKey.bool("skyzer_beyond.kit." + k, def, "Kit " + k)));
    }

    public static PermissionKey<Boolean> warp(String name, boolean def) {
        return WARPS.computeIfAbsent(name, k -> PermissionKeys.register(PermissionKey.bool("skyzer_beyond.warp." + k, def, "Warp " + k)));
    }

    /** Force le chargement de la classe. */
    public static void init() {
        fr.eriniumgroup.skyzer.core.permission.StaffShield.init();
    }
}
