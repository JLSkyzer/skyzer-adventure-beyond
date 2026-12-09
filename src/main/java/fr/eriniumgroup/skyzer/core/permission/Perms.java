package fr.eriniumgroup.skyzer.core.permission;

import fr.eriniumgroup.api.PermissionKey;
import fr.eriniumgroup.api.RankAPI;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.level.ServerPlayer;

import java.util.function.Predicate;

/** Accès aux permissions Erinium Rank Renewed. */
public final class Perms {

    private Perms() {}

    public static boolean has(ServerPlayer p, String node, boolean def) {
        return RankAPI.hasPermission(p, node, def);
    }

    public static <T> T get(ServerPlayer p, PermissionKey<T> key) {
        return RankAPI.get(p, key);
    }

    public static boolean isStaff(ServerPlayer p) {
        return has(p, "skyzer_beyond.staff", p.hasPermissions(2));
    }

    /** Prédicat {@code requires} d'une commande : nœud {@code skyzer_beyond.command.<name>}. */
    public static Predicate<CommandSourceStack> command(String name, boolean playerDefault) {
        return src -> {
            if (src.getEntity() instanceof ServerPlayer p) {
                return has(p, "skyzer_beyond.command." + name, playerDefault || p.hasPermissions(2));
            }
            return src.hasPermission(2);
        };
    }
}
