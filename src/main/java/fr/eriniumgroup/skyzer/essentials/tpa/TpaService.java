package fr.eriniumgroup.skyzer.essentials.tpa;

import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.essentials.EssentialsConfig;
import fr.eriniumgroup.skyzer.essentials.teleport.TeleportService;
import fr.eriniumgroup.skyzer.essentials.teleport.TeleportTarget;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Demandes de téléportation : une en attente par couple, expiration configurable. Fil serveur seulement. */
public final class TpaService {

    public record TpaRequest(UUID from, UUID to, boolean here, long expiresTick) {}

    private static final List<TpaRequest> REQUESTS = new ArrayList<>();

    private TpaService() {}

    public static void resetForTests() {
        REQUESTS.clear();
    }

    /** Enregistre une demande ; le délai entre deux demandes est vérifié par {@link TpaCommands#ask}. */
    public static void request(ServerPlayer from, ServerPlayer to, boolean here) {
        long now = from.server.getTickCount();
        REQUESTS.removeIf(r -> r.from().equals(from.getUUID()) && r.to().equals(to.getUUID()));
        REQUESTS.add(new TpaRequest(from.getUUID(), to.getUUID(), here, now + EssentialsConfig.TPA_EXPIRE_SECONDS.get() * 20L));
    }

    /** Dernière demande reçue par {@code to} (et émise par {@code from} si non nul), non expirée. */
    public static Optional<TpaRequest> find(MinecraftServer server, UUID to, UUID from) {
        long now = server.getTickCount();
        REQUESTS.removeIf(r -> r.expiresTick() < now);
        TpaRequest best = null;
        for (TpaRequest r : REQUESTS) {
            if (r.to().equals(to) && (from == null || r.from().equals(from))) {
                best = r;
            }
        }
        return Optional.ofNullable(best);
    }

    /** Annule les demandes envoyées par ce joueur ; rend leur nombre. */
    public static int cancelFrom(UUID from) {
        int before = REQUESTS.size();
        REQUESTS.removeIf(r -> r.from().equals(from));
        return before - REQUESTS.size();
    }

    public static void remove(TpaRequest r) {
        REQUESTS.remove(r);
    }

    /** Accepte : celui qui se déplace part vers la position courante de l'autre, lue à l'arrivée. */
    public static boolean accept(MinecraftServer server, TpaRequest r) {
        ServerPlayer from = server.getPlayerList().getPlayer(r.from()), to = server.getPlayerList().getPlayer(r.to());
        remove(r);
        if (from == null || to == null) {
            if (to != null) {
                to.sendSystemMessage(Texts.tr("essentials.tpa.gone"));
            }
            return false;
        }
        ServerPlayer mover = r.here() ? to : from, dest = r.here() ? from : to;
        UUID destId = dest.getUUID();
        // le délai de la commande a compté à l'envoi de la demande
        return TeleportService.start(mover, () -> {
            ServerPlayer d = server.getPlayerList().getPlayer(destId);
            return d == null || !d.isAlive() ? null : TeleportTarget.of(d);
        }, "tpa_accept", true, x -> true);
    }
}
