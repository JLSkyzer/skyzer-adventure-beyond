package fr.eriniumgroup.skyzer.mail.relay;

import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.essentials.chat.IgnoreService;
import fr.eriniumgroup.skyzer.essentials.player.PlayerRecords;
import fr.eriniumgroup.skyzer.essentials.sanction.SanctionService;
import fr.eriniumgroup.skyzer.mail.Mail;
import fr.eriniumgroup.skyzer.mail.MailKind;
import fr.eriniumgroup.skyzer.mail.MailService;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** Message d'un joueur à un autre (§9.5), commun à l'écran et à {@code /mail send}. */
public final class MailSend {

    public enum Result { SENT, DISABLED, INVALID_TEXT, UNKNOWN_PLAYER, SELF, MUTED, TOO_FAST, TOO_MANY_UNREAD, FULL }

    private static final Map<MinecraftServer, SendThrottle> THROTTLES = new WeakHashMap<>();

    private MailSend() {}

    public static Result send(ServerPlayer from, String to, String text) {
        if (!PostalConfig.enabled() || !Guard.realPlayer(from)) {
            return Result.DISABLED;
        }
        String body = text == null ? "" : text.replace("§", "").strip();
        if (!Guard.shortString(body, PostalConfig.messageMax())) {
            return Result.INVALID_TEXT;
        }
        var record = to == null || to.length() > 16 ? null
                : PlayerRecords.get(from.server).byName(to.strip()).orElse(null);
        if (record == null) {
            return Result.UNKNOWN_PLAYER;
        }
        if (record.id().equals(from.getUUID())) {
            return Result.SELF;
        }
        long now = System.currentTimeMillis();
        if (SanctionService.get(from.server).activeMute(from.getUUID(), now).isPresent()) {
            return Result.MUTED;
        }
        SendThrottle throttle = THROTTLES.computeIfAbsent(from.server, s -> new SendThrottle());
        if (!throttle.ready(from.getUUID(), record.id(), now, PostalConfig.messageDelaySeconds() * 1000L)) {
            return Result.TOO_FAST;
        }
        // Ignoré : l'expéditeur ne l'apprend pas (même délai que pour un envoi réel).
        if (IgnoreService.get(from.server).isIgnoring(record.id(), from.getUUID())) {
            throttle.sent(from.getUUID(), record.id(), now);
            return Result.SENT;
        }
        MailService mail = MailService.get(from.server);
        String name = from.getGameProfile().getName();
        if (mail.unreadMessagesFrom(record.id(), name) >= PostalConfig.maxUnreadPerSender()) {
            return Result.TOO_MANY_UNREAD;
        }
        if (!mail.canAcceptMessage(record.id())) {
            return Result.FULL;
        }
        throttle.sent(from.getUUID(), record.id(), now);
        mail.deliver(record.id(), Mail.create(MailKind.MESSAGE, name, Texts.tr("mail.message_from", name), body,
                List.of(), 0));
        return Result.SENT;
    }
}
