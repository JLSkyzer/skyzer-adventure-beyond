package fr.eriniumgroup.skyzer.core.permission;

import com.mojang.authlib.GameProfile;
import fr.eriniumgroup.api.PermissionKey;
import fr.eriniumgroup.api.PermissionKeys;
import fr.eriniumgroup.api.RankAPI;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/** Qui, dans le staff, peut agir sur qui. Vaut aussi pour une cible déconnectée. */
public final class StaffShield {

    /** Niveau de la console et des opérateurs complets. */
    private static final int FULL = 4;

    public static final PermissionKey<Boolean> MANAGE = PermissionKeys.register(PermissionKey.bool("skyzer_beyond.staff.manage", false,
            "Can act on other staff members (sudo, sanctions, account reset)"));

    private StaffShield() {}

    /** Charge la classe : la clé s'enregistre. */
    public static void init() {}

    /** Opérateur du serveur, ou responsable du staff. */
    public static boolean admin(MinecraftServer server, GameProfile p) {
        return server.getProfilePermissions(p) >= 3 || RankAPI.get(p.getId(), MANAGE);
    }

    public static boolean staff(MinecraftServer server, GameProfile p) {
        return admin(server, p) || server.getProfilePermissions(p) >= 2 || RankAPI.hasPermission(p.getId(), "skyzer_beyond.staff", false);
    }

    /** Vrai si cette cible est au-dessus de l'auteur : un administrateur ne cède qu'à la console et aux opérateurs complets. */
    public static boolean blocks(CommandSourceStack src, GameProfile target) {
        if (src.hasPermission(FULL)) {
            return false;
        }
        if (admin(src.getServer(), target)) {
            return true;
        }
        return staff(src.getServer(), target) && !(src.getEntity() instanceof ServerPlayer p && admin(src.getServer(), p.getGameProfile()));
    }

    /** La console, et rien d'autre : ni joueur, ni bloc de commande. */
    public static boolean console(CommandSourceStack src) {
        return src.getEntity() == null && src.hasPermission(FULL);
    }
}
