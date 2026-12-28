package fr.eriniumgroup.skyzer.economy;

import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.mail.Mail;
import fr.eriniumgroup.skyzer.mail.MailKind;
import fr.eriniumgroup.skyzer.mail.MailService;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import javax.annotation.Nullable;

/** Virement entre joueurs : l'émetteur paie montant + taxe, le bénéficiaire reçoit exactement le montant. */
public final class PaymentService {

    /** Dernier virement de chaque joueur (horloge du système). */
    private static final Map<MinecraftServer, Map<UUID, Long>> LAST = new WeakHashMap<>();

    private PaymentService() {}

    /** Pourquoi un joueur ne peut pas envoyer cette somme, solde mis à part : code court, ou {@code null}. */
    @Nullable
    public static String refusal(MinecraftServer s, UUID from, UUID to, long cents) {
        if (!EconomyConfig.enabled()) {
            return "disabled";
        }
        if (from.equals(to)) {
            return "self";
        }
        if (cents <= 0) {
            return "invalid_amount";
        }
        if (cents < EconomyConfig.MIN_PAY_CENTS.get()) {
            return "too_small";
        }
        Long last = LAST.getOrDefault(s, Map.of()).get(from);
        return last != null && System.currentTimeMillis() - last < EconomyConfig.PAY_DELAY_SECONDS.get() * 1000L ? "too_fast" : null;
    }

    /** Virement demandé par un joueur : montant minimum et délai compris. */
    public static TxResult send(ServerPlayer from, UUID to, long cents, String ref) {
        String no = refusal(from.server, from.getUUID(), to, cents);
        if (no != null) {
            return TxResult.fail(EconomyService.get(from.server).balance(from.getUUID()),
                    Texts.tr("economy.error." + no, Money.format(EconomyConfig.MIN_PAY_CENTS.get(), Money.locale(from))));
        }
        TxResult r = pay(from.server, from.getUUID(), to, cents, EconomyConfig.payTaxBasisPoints(), ref);
        if (r.ok()) {
            LAST.computeIfAbsent(from.server, k -> new HashMap<>()).put(from.getUUID(), System.currentTimeMillis());
        }
        return r;
    }

    /** Un seul avis non lu par expéditeur : les virements suivants s'y ajoutent. */
    private static void notice(MinecraftServer s, UUID to, String fromName, long cents) {
        MailService mail = MailService.get(s);
        long total = cents;
        Mail before = mail.unreadNotice(to, fromName, "skyzer_beyond.economy.pay.mail_subject").orElse(null);
        if (before != null) {
            total += Money.parse(before.body().replace(",", "").replace("⟡", "")).orElse(0);
            mail.take(to, before.id());
        }
        mail.deliver(to, Mail.create(MailKind.SYSTEM, fromName, Texts.tr("economy.pay.mail_subject", fromName),
                Money.format(total, Locale.ENGLISH), List.of(), 0));
    }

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
            notice(s, to, fromName, cents);
        }
        return TxResult.ok(after);
    }
}
