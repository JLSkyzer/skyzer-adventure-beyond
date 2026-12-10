package fr.eriniumgroup.skyzer.chronicles.book;

import fr.eriniumgroup.skyzer.chronicles.ChroniclesConfig;
import fr.eriniumgroup.skyzer.chronicles.ChroniclesContent;
import fr.eriniumgroup.skyzer.chronicles.ChroniclesService;
import fr.eriniumgroup.skyzer.chronicles.progress.ChroniclesData;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.economy.reward.ItemReward;
import fr.eriniumgroup.skyzer.economy.reward.RewardGranter;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.Optional;

/** Le livre donné une seule fois, à la première entrée réelle. */
public final class StarterBook {

    private StarterBook() {}

    /** Vrai si le livre vient d'être donné. Rien n'est marqué quand le don est désactivé. */
    public static boolean grantIfFirst(ServerPlayer p) {
        if (!ChroniclesConfig.enabled() || !ChroniclesConfig.GIVE_STARTER_BOOK.get() || !Guard.realPlayer(p)) {
            return false;
        }
        ChroniclesData data = ChroniclesService.get(p.server).data();
        if (!data.starterBookGiven.add(p.getUUID())) {
            return false;
        }
        data.setDirty();
        RewardGranter.grant(p, List.of(new ItemReward(ChroniclesContent.CHRONICLES_BOOK.getId(), 1, Optional.empty())),
                "chronicles:starter_book");
        return true;
    }
}
