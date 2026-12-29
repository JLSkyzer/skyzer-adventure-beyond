package fr.eriniumgroup.skyzer.core.network;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;

import java.util.UUID;
import javax.annotation.Nullable;

/** Validation des intentions client : tout paquet est une demande, jamais un ordre (§16). */
public final class Guard {

    /** Joueur dont une page attend la réponse, et s'il était trop loin de ce qu'il visait (fil du serveur). */
    @Nullable private static UUID watched;
    private static boolean tooFar;

    private Guard() {}

    /** Commence, ou finit avec {@code null}, l'action de page de ce joueur. */
    public static void watch(@Nullable UUID player) {
        watched = player;
        tooFar = false;
    }

    /** Vrai si {@link #near} a refusé le joueur observé. */
    public static boolean tooFar() {
        return tooFar;
    }

    /** Joueur présent dans la dimension du bloc, chunk chargé (sans le charger), à moins de {@code maxDist}. */
    public static boolean near(ServerPlayer p, BlockPos pos, double maxDist) {
        return near(p, p.serverLevel().dimension(), pos, maxDist);
    }

    public static boolean near(ServerPlayer p, ResourceKey<Level> dim, BlockPos pos, double maxDist) {
        boolean near = within(p, dim, pos, maxDist);
        if (!near && watched != null && p != null && watched.equals(p.getUUID())) {
            tooFar = true;
        }
        return near;
    }

    private static boolean within(ServerPlayer p, ResourceKey<Level> dim, BlockPos pos, double maxDist) {
        if (p == null || p.isRemoved() || p.serverLevel().dimension() != dim) {
            return false;
        }
        if (!p.serverLevel().hasChunkAt(pos)) {
            return false;
        }
        return p.position().distanceToSqr(Vec3.atCenterOf(pos)) <= maxDist * maxDist;
    }

    public static boolean positive(long v) {
        return v > 0;
    }

    public static boolean between(long v, long min, long max) {
        return v >= min && v <= max;
    }

    /** Texte non nul de 1 à {@code max} caractères, sans caractère de contrôle. */
    public static boolean shortString(String s, int max) {
        if (s == null || s.isEmpty() || s.length() > max) {
            return false;
        }
        for (int i = 0; i < s.length(); i++) {
            if (Character.isISOControl(s.charAt(i))) {
                return false;
            }
        }
        return true;
    }

    /** Vrai joueur connecté ; les faux joueurs (Create, Mekanism…) sont refusés avant toute comparaison d'UUID. */
    public static boolean realPlayer(Player p) {
        return p instanceof ServerPlayer sp
                && !(p instanceof FakePlayer)
                && sp.connection != null
                && sp.server.getPlayerList().getPlayer(sp.getUUID()) == sp;
    }
}
