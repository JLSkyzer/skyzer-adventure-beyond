package fr.eriniumgroup.skyzer.chronicles;

import fr.eriniumgroup.api.PermissionKey;
import fr.eriniumgroup.api.PermissionKeys;
import fr.eriniumgroup.skyzer.core.permission.Perms;
import net.minecraft.server.level.ServerPlayer;

/** Permissions des Chroniques. */
public final class ChroniclesPermissions {

    public static final String EDIT = "skyzer_beyond.chronicles.edit";

    public static final PermissionKey<Boolean> EDIT_KEY = PermissionKeys.register(
            PermissionKey.bool(EDIT, false, "Éditer les Chroniques"));

    private ChroniclesPermissions() {}

    public static void init() {}

    /** Staff, ou porteur du nœud d'édition. */
    public static boolean canEdit(ServerPlayer p) {
        return Perms.isStaff(p) || Perms.has(p, EDIT, false);
    }
}
