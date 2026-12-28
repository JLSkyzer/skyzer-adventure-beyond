package fr.eriniumgroup.skyzer.economy.borne;

import com.google.gson.JsonObject;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.economy.*;
import fr.eriniumgroup.skyzer.web.WebActionRouter;
import fr.eriniumgroup.skyzer.web.WebNet;
import fr.eriniumgroup.skyzer.web.WebSessions;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.UUID;

/**
 * Actions de la page de la Borne. Le serveur valide tout : le menu ouvert par CE joueur doit être une Borne à la
 * position de la session (celle du serveur, jamais de la page), encore valide, et le joueur un vrai joueur.
 */
public final class BorneActions {

    public static final String SCREEN = "borne";
    /** Codes de message de résultat : clés {@code skyzer_beyond.economy.borne.msg.<code>}. */
    public static final List<String> MESSAGES = List.of("deposited", "withdrawn", "transferred", "invalid_amount",
            "not_representable", "insufficient_funds", "no_space", "unknown_player", "nothing_to_deposit", "self", "too_small",
            "too_fast", "overflow");

    private BorneActions() {}

    public static void register() {
        WebActionRouter.register(SCREEN, "deposit_all", (p, in) -> deposit(p));
        WebActionRouter.register(SCREEN, "withdraw", (p, in) -> withdraw(p, str(in, "amount", 32)));
        WebActionRouter.register(SCREEN, "transfer", (p, in) -> transfer(p, str(in, "to", 16), str(in, "amount", 32)));
        WebActionRouter.register(SCREEN, "history", (p, in) -> history(p, in));
    }

    private static String str(JsonObject o, String k, int max) {
        if (!o.has(k) || !o.get(k).isJsonPrimitive()) {
            return "";
        }
        String s = o.get(k).getAsString();
        return s.length() > max ? "" : s;
    }

    private static Optional<BorneMenu> menu(ServerPlayer p) {
        if (!EconomyConfig.enabled() || !Guard.realPlayer(p) || !(p.containerMenu instanceof BorneMenu m)) {
            return Optional.empty();
        }
        Optional<BlockPos> pos = WebSessions.pos(p);
        if (pos.isEmpty() || !pos.get().equals(m.pos()) || !m.stillValid(p)) {
            return Optional.empty();
        }
        return Optional.of(m);
    }

    private static String ref(BorneMenu m) {
        return "borne:" + m.pos().getX() + "," + m.pos().getY() + "," + m.pos().getZ();
    }

    private static void push(ServerPlayer p, int page, String key, Object... args) {
        WebNet.push(p, SCREEN, BorneState.of(p, page, key == null ? null : "skyzer_beyond.economy.borne.msg." + key, args));
    }

    public static void deposit(ServerPlayer p) {
        Optional<BorneMenu> m = menu(p);
        if (m.isEmpty()) {
            return;
        }
        var r = BorneOps.depositAll(EconomyService.get(p.server), p.getUUID(), p.getInventory(), 36, ref(m.get()));
        EconomyService.get(p.server).handled(p, r.cents());
        p.containerMenu.broadcastChanges();
        if (r.cents() == 0) {
            push(p, 0, "nothing_to_deposit");
        } else {
            push(p, 0, "deposited", Money.format(r.cents(), Money.locale(p)));
        }
    }

    public static void withdraw(ServerPlayer p, String amount) {
        Optional<BorneMenu> m = menu(p);
        if (m.isEmpty()) {
            return;
        }
        OptionalLong cents = Money.parse(amount);
        if (cents.isEmpty()) {
            push(p, 0, "invalid_amount");
            return;
        }
        var r = BorneOps.withdraw(EconomyService.get(p.server), p.getUUID(), cents.getAsLong(), p.getInventory(), 36, ref(m.get()));
        if (r == BorneOps.WithdrawResult.OK) {
            EconomyService.get(p.server).handled(p, -cents.getAsLong());
        }
        p.containerMenu.broadcastChanges();
        switch (r) {
            case OK -> push(p, 0, "withdrawn", Money.format(cents.getAsLong(), Money.locale(p)));
            default -> push(p, 0, r.name().toLowerCase(Locale.ROOT));
        }
    }

    public static void transfer(ServerPlayer p, String to, String amount) {
        Optional<BorneMenu> m = menu(p);
        if (m.isEmpty()) {
            return;
        }
        OptionalLong cents = Money.parse(amount);
        EconomyService e = EconomyService.get(p.server);
        if (cents.isEmpty() || cents.getAsLong() <= 0) {
            push(p, 0, "invalid_amount");
            return;
        }
        Optional<UUID> target = to.isEmpty() ? Optional.empty() : e.findByName(to);
        if (target.isEmpty()) {
            push(p, 0, "unknown_player");
            return;
        }
        String no = PaymentService.refusal(p.server, p.getUUID(), target.get(), cents.getAsLong());
        if (no != null) {
            push(p, 0, no, Money.format(EconomyConfig.MIN_PAY_CENTS.get(), Money.locale(p)));
            return;
        }
        int bp = EconomyConfig.payTaxBasisPoints();
        TxResult r = PaymentService.send(p, target.get(), cents.getAsLong(), ref(m.get()));
        if (r.ok()) {
            push(p, 0, "transferred", Money.format(cents.getAsLong(), Money.locale(p)), e.nameOf(target.get()));
        } else if (e.balance(p.getUUID()) < cents.getAsLong() + PaymentMath.tax(cents.getAsLong(), bp)) {
            push(p, 0, "insufficient_funds");
        } else {
            push(p, 0, "overflow");
        }
    }

    public static void history(ServerPlayer p, JsonObject in) {
        if (menu(p).isEmpty()) {
            return;
        }
        int page = in.has("page") && in.get("page").isJsonPrimitive() && in.get("page").getAsJsonPrimitive().isNumber()
                ? Math.max(0, Math.min(4, in.get("page").getAsInt())) : 0;
        push(p, page, null);
    }
}
