package fr.eriniumgroup.skyzer.shop;

import fr.eriniumgroup.api.PermissionKey;
import fr.eriniumgroup.api.PermissionKeys;
import fr.eriniumgroup.skyzer.core.permission.Perms;
import net.minecraft.server.level.ServerPlayer;

/** Permissions du Comptoir. La pose du Comptoir n'a pas de nœud : le staff seul, par {@code ProtectedBlock}. */
public final class ShopPermissions {

    public static final String EDIT = "skyzer_beyond.shop.edit";

    public static final PermissionKey<Boolean> EDIT_KEY = PermissionKeys.register(
            PermissionKey.bool(EDIT, false, "Comptoir : éditer le catalogue et les stocks"));

    private ShopPermissions() {}

    public static void init() {}

    /** Staff, ou porteur du nœud d'édition. */
    public static boolean canEdit(ServerPlayer p) {
        return Perms.isStaff(p) || Perms.has(p, EDIT, false);
    }
}
