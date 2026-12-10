package fr.eriniumgroup.skyzer.mail.relay;

import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.essentials.chat.IgnoreService;
import fr.eriniumgroup.skyzer.essentials.player.PlayerRecords;
import fr.eriniumgroup.skyzer.essentials.sanction.SanctionService;
import fr.eriniumgroup.skyzer.mail.Mail;
import fr.eriniumgroup.skyzer.mail.MailKind;
import fr.eriniumgroup.skyzer.mail.MailService;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;

/** Message d'un joueur à un autre (§9.5), commun à l'écran et à {@code /mail send}. */
public final class MailSend {

    public enum Result { SENT, DISABLED, INVALID_TEXT, UNKNOWN_PLAYER, SELF, MUTED, FULL }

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
        if (SanctionService.get(from.server).activeMute(from.getUUID(), System.currentTimeMillis()).isPresent()) {
            return Result.MUTED;
        }
        // Ignoré : l'expéditeur ne l'apprend pas.
        if (IgnoreService.get(from.server).isIgnoring(record.id(), from.getUUID())) {
            return Result.SENT;
        }
        MailService mail = MailService.get(from.server);
        if (!mail.canAcceptMessage(record.id())) {
            return Result.FULL;
        }
        String name = from.getGameProfile().getName();
        mail.deliver(record.id(), Mail.create(MailKind.MESSAGE, name, Texts.tr("mail.message_from", name), body,
                List.of(), 0));
        return Result.SENT;
    }
}
