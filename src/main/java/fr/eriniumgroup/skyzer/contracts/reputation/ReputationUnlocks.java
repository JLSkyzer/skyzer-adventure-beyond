package fr.eriniumgroup.skyzer.contracts.reputation;

import fr.eriniumgroup.skyzer.contracts.ContractsFiles;
import fr.eriniumgroup.skyzer.contracts.profile.CosmeticService;
import fr.eriniumgroup.skyzer.contracts.profile.TitleService;
import fr.eriniumgroup.skyzer.core.progress.ReputationChangedEvent;
import fr.eriniumgroup.skyzer.core.progress.ReputationService;
import fr.eriniumgroup.skyzer.core.progress.SkyzerOrder;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.economy.Money;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.server.ServerLifecycleHooks;

import java.util.List;
import java.util.UUID;

/** Débloque titres et cosmétiques des paliers atteints. Rejouable sans effet : un acquis reste acquis. */
public final class ReputationUnlocks {

    private ReputationUnlocks() {}

    public static void onChanged(ReputationChangedEvent event) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) {
            return;
        }
        unlock(server, event.player(), event.order(), event.newValue());
        ServerPlayer p = server.getPlayerList().getPlayer(event.player());
        if (p == null) {
            return;
        }
        String lang = "fr".equals(Money.locale(p).getLanguage()) ? "fr_fr" : "en_us";
        for (ReputationTier tier : tiers(event.order())) {
            if (tier.min() > event.oldValue() && tier.min() <= event.newValue()) {
                p.sendSystemMessage(Texts.tr("contracts.reputation.tier_up", tier.name().toComponent(lang),
                        Texts.tr("contracts.order_short." + event.order().id())));
            }
        }
    }

    /** À la connexion : rattrape les paliers ajoutés au fichier après coup. */
    public static void catchUp(ServerPlayer p) {
        ReputationService reputation = ReputationService.get(p.server);
        for (SkyzerOrder order : SkyzerOrder.values()) {
            unlock(p.server, p.getUUID(), order, reputation.get(p.getUUID(), order));
        }
    }

    private static List<ReputationTier> tiers(SkyzerOrder order) {
        return ContractsFiles.get().reputation().getOrDefault(order, List.of());
    }

    private static void unlock(MinecraftServer server, UUID player, SkyzerOrder order, long reputation) {
        for (ReputationTier tier : tiers(order)) {
            if (tier.min() <= reputation) {
                tier.titles().forEach(id -> TitleService.get(server).unlock(player, id));
                tier.cosmetics().forEach(id -> CosmeticService.get(server).unlock(player, id));
            }
        }
    }
}
