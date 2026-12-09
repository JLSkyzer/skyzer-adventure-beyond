package fr.eriniumgroup.skyzer.economy.reward;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.mail.MailKind;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;

/** Applique une liste de récompenses dans l'ordre, puis livre les objets. */
public final class RewardGranter {

    private RewardGranter() {}

    public static void grant(ServerPlayer p, List<Reward> rewards, String ref) {
        if (!Guard.realPlayer(p)) {
            SkyzerBeyond.LOGGER.warn("[skyzer_beyond] récompense refusée à un faux joueur ({})", ref);
            return;
        }
        RewardContext ctx = new RewardContext(ref);
        for (Reward r : rewards) {
            try {
                r.apply(p, ctx);
            } catch (RuntimeException e) {
                SkyzerBeyond.LOGGER.error("[skyzer_beyond] récompense {} en échec ({}) : {}", r.type(), ref, e.toString());
            }
        }
        ItemDelivery.giveOrMail(p, ctx.items(), MailKind.REWARD, Texts.tr("economy.reward.mail_subject"), ref);
    }
}
