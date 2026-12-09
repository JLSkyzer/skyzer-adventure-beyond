package fr.eriniumgroup.skyzer.economy;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.UUID;

/** Source unique du classement « fortune » : soldes décroissants, joueurs {@code baltop_hidden} exclus. */
public final class FortuneRanking {

    private static final String HIDDEN = "skyzer_beyond.economy.baltop_hidden";

    private FortuneRanking() {}

    public static boolean hidden(MinecraftServer server, UUID id) {
        ServerPlayer p = server.getPlayerList().getPlayer(id);
        return p != null ? fr.eriniumgroup.skyzer.core.permission.Perms.has(p, HIDDEN, false)
                : fr.eriniumgroup.api.RankAPI.hasPermission(id, HIDDEN, false);
    }

    public static List<BalanceEntry> top(MinecraftServer server, int n) {
        return EconomyService.get(server).top(n, id -> hidden(server, id));
    }
}
