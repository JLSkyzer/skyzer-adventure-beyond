package fr.eriniumgroup.skyzer.economy.reward;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.mail.Mail;
import fr.eriniumgroup.skyzer.mail.MailKind;
import fr.eriniumgroup.skyzer.mail.MailService;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.UUID;

/** Applique une liste de récompenses dans l'ordre, puis livre les objets. */
public final class RewardGranter {

    private RewardGranter() {}

    public static void grant(ServerPlayer p, List<Reward> rewards, String ref) {
        if (!Guard.realPlayer(p)) {
            SkyzerBeyond.LOGGER.warn("[skyzer_beyond] reward refused to a fake player ({})", ref);
            return;
        }
        RewardContext ctx = new RewardContext(ref);
        apply(p, rewards, ctx);
        ItemDelivery.giveOrMail(p, ctx.items(), MailKind.REWARD, Texts.tr("economy.reward.mail_subject"), ref);
    }

    /** Objets et Éclats en un courrier ; le reste (expérience, titre…) est donné tout de suite. */
    public static void mail(ServerPlayer p, List<Reward> rewards, Component subject, String ref) {
        if (!Guard.realPlayer(p)) {
            return;
        }
        RewardContext ctx = RewardContext.mail(ref);
        apply(p, rewards, ctx);
        if (!ctx.items().isEmpty() || ctx.cents() > 0) {
            MailService.get(p.server).deliver(p.getUUID(), new Mail(UUID.randomUUID(), System.currentTimeMillis(),
                    MailKind.REWARD, "Skyzer", subject, "", ctx.items(), ctx.cents()));
        }
    }

    /** Dans une remise déjà commencée (lot d'une table). */
    public static void apply(ServerPlayer p, List<Reward> rewards, RewardContext ctx) {
        for (Reward r : rewards) {
            try {
                r.apply(p, ctx);
            } catch (RuntimeException e) {
                SkyzerBeyond.LOGGER.error("[skyzer_beyond] reward {} failed ({}): {}", r.type(), ctx.ref(), e.toString());
            }
        }
    }
}
