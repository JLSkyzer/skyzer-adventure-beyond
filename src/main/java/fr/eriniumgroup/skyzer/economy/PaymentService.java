package fr.eriniumgroup.skyzer.economy;

import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.mail.Mail;
import fr.eriniumgroup.skyzer.mail.MailKind;
import fr.eriniumgroup.skyzer.mail.MailService;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.UUID;

/** Virement entre joueurs : l'émetteur paie montant + taxe, le bénéficiaire reçoit exactement le montant. */
public final class PaymentService {

    private PaymentService() {}

    public static TxResult pay(MinecraftServer s, UUID from, UUID to, long cents, int taxBasisPoints, String ref) {
        EconomyService e = EconomyService.get(s);
        if (from.equals(to)) {
            return TxResult.fail(e.balance(from), Texts.tr("economy.error.self"));
        }
        if (cents <= 0) {
            return TxResult.fail(e.balance(from), Texts.tr("economy.error.invalid_amount"));
        }
        long tax = PaymentMath.tax(cents, taxBasisPoints);
        if (e.balance(from) < cents + tax) {
            return TxResult.fail(e.balance(from), Texts.tr("economy.error.insufficient"));
        }
        TxResult r = e.transfer(from, to, cents, TxType.PAY, ref);
        if (!r.ok()) {
            return r;
        }
        long after = r.balanceAfter();
        if (tax > 0) {
            TxResult t = e.destroy(from, tax, TxType.TAX, ref);
            after = t.balanceAfter();
        }
        ServerPlayer target = s.getPlayerList().getPlayer(to);
        String fromName = e.nameOf(from);
        if (target != null) {
            target.sendSystemMessage(Texts.tr("economy.pay.received", Money.format(cents, Money.locale(target)), fromName));
        } else {
            MailService.get(s).deliver(to, Mail.create(MailKind.SYSTEM, fromName,
                    Texts.tr("economy.pay.mail_subject", fromName), Money.format(cents, java.util.Locale.ENGLISH), List.of(), 0));
        }
        return TxResult.ok(after);
    }
}
