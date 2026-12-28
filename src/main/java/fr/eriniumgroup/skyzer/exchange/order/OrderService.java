package fr.eriniumgroup.skyzer.exchange.order;

import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.economy.EconomyService;
import fr.eriniumgroup.skyzer.economy.Money;
import fr.eriniumgroup.skyzer.economy.TxType;
import fr.eriniumgroup.skyzer.exchange.ExchangeConfig;
import fr.eriniumgroup.skyzer.exchange.common.ExchangeDelivery;
import fr.eriniumgroup.skyzer.exchange.common.ExchangeMath;
import fr.eriniumgroup.skyzer.exchange.common.ItemMatcher;
import fr.eriniumgroup.skyzer.mail.Mail;
import fr.eriniumgroup.skyzer.mail.MailKind;
import fr.eriniumgroup.skyzer.mail.MailService;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.OptionalLong;
import java.util.UUID;

/** Ordres d'achat (§9.3) : argent bloqué à la création, livraisons partielles, remboursement du reste. */
public final class OrderService {

    public enum Result {
        OK, DISABLED, BAD_REQUEST, NEEDS_EXACT, TOO_MANY, NO_FUNDS, NOT_FOUND, OWN_ORDER, EXPIRED, NO_ITEMS, OVERFLOW
    }

    private static final long DAY = 86_400_000L;

    private OrderService() {}

    public static long countOf(MinecraftServer server, UUID buyer) {
        return OrderData.get(server).all().stream().filter(o -> o.buyer().equals(buyer)).count();
    }

    public static Result create(ServerPlayer p, ItemStack source, boolean matchNbt, int quantity, long unitPriceCents) {
        if (!ExchangeConfig.enabled()) {
            return Result.DISABLED;
        }
        if (!Guard.realPlayer(p) || source.isEmpty() || !Guard.between(quantity, 1, ExchangeConfig.orderMaxQuantity())
                || !Guard.between(unitPriceCents, 1, ExchangeConfig.maxUnitPrice())) {
            return Result.BAD_REQUEST;
        }
        if (!matchNbt && ItemMatcher.needsExact(source.getItem())) {
            return Result.NEEDS_EXACT;
        }
        ItemStack template = ItemMatcher.template(source, matchNbt);
        if (template.hasTag() && template.getTag().toString().length() > 4096) {
            return Result.BAD_REQUEST;
        }
        OptionalLong lock = ExchangeMath.orderLock(quantity, unitPriceCents);
        if (lock.isEmpty() || lock.getAsLong() > Money.MAX_CENTS) {
            return Result.OVERFLOW;
        }
        if (countOf(p.server, p.getUUID()) >= ExchangeConfig.orderMaxPerPlayer()) {
            return Result.TOO_MANY;
        }
        UUID id = UUID.randomUUID();
        if (!EconomyService.get(p.server).debit(p.getUUID(), lock.getAsLong(), TxType.ORDER, "order:" + id + ":lock").ok()) {
            return Result.NO_FUNDS;
        }
        long now = System.currentTimeMillis();
        OrderData.get(p.server).put(new BuyOrder(id, p.getUUID(), p.getGameProfile().getName(), template, matchNbt,
                quantity, quantity, unitPriceCents, lock.getAsLong(), now,
                now + ExchangeConfig.orderExpiryDays() * DAY, null));
        return Result.OK;
    }

    /** Honore jusqu'à {@code qty} unités avec les objets de l'inventaire du vendeur. */
    public static Result fill(ServerPlayer p, UUID id, int qty) {
        if (!ExchangeConfig.enabled()) {
            return Result.DISABLED;
        }
        if (!Guard.realPlayer(p) || !p.isAlive() || p.isSpectator() || qty <= 0) {
            return Result.BAD_REQUEST;
        }
        OrderData data = OrderData.get(p.server);
        BuyOrder o = data.get(id);
        if (o == null || o.remaining() <= 0 || o.template().isEmpty()) {
            return Result.NOT_FOUND;
        }
        if (o.buyer().equals(p.getUUID())) {
            return Result.OWN_ORDER;
        }
        if (o.expiresAt() <= System.currentTimeMillis()) {
            return Result.EXPIRED;
        }
        int n = Math.min(qty, o.remaining());
        OptionalLong pay = ExchangeMath.total(n, o.unitPriceCents());
        if (pay.isEmpty() || pay.getAsLong() > o.heldCents()) {
            return Result.BAD_REQUEST;
        }
        if (ExchangeDelivery.countMatching(p.getInventory(), o.template(), o.matchNbt()) < n) {
            return Result.NO_ITEMS;
        }
        EconomyService eco = EconomyService.get(p.server);
        if (eco.balance(p.getUUID()) > Money.MAX_CENTS - pay.getAsLong()) {
            return Result.OVERFLOW;
        }
        List<ItemStack> taken = ExchangeDelivery.takeMatching(p.getInventory(), o.template(), o.matchNbt(), n);
        eco.credit(p.getUUID(), pay.getAsLong(), TxType.ORDER, "order:" + id);
        eco.handled(p, pay.getAsLong());
        UUID mail = mail(p.server, o, ExchangeDelivery.split(taken));
        BuyOrder after = o.filled(n, pay.getAsLong(), mail);
        if (after.remaining() <= 0) {
            data.remove(id);
        } else {
            data.put(after);
        }
        p.containerMenu.broadcastChanges();
        return Result.OK;
    }

    /** Un seul courrier par ordre tant qu'il n'est pas vidé : des livraisons à l'unité ne remplissent pas la boîte. */
    private static UUID mail(MinecraftServer server, BuyOrder o, List<ItemStack> items) {
        MailService mail = MailService.get(server);
        if (o.mailId() != null && mail.appendItems(o.buyer(), o.mailId(), items)) {
            return o.mailId();
        }
        Mail m = Mail.create(MailKind.ORDER, "Skyzer",
                Texts.tr("exchange.orders.mail_received", o.template().getHoverName()), "", items, 0);
        mail.deliver(o.buyer(), m);
        return m.id();
    }

    public static Result cancel(ServerPlayer p, UUID id) {
        BuyOrder o = OrderData.get(p.server).get(id);
        if (!Guard.realPlayer(p) || o == null) {
            return Result.NOT_FOUND;
        }
        if (!o.buyer().equals(p.getUUID())) {
            return Result.BAD_REQUEST;
        }
        return refund(p.server, o, "order:" + id + ":cancel") ? Result.OK : Result.OVERFLOW;
    }

    /** Annulation par le staff : le joueur récupère l'argent bloqué et l'apprend par courrier. */
    public static boolean cancelByStaff(MinecraftServer server, UUID id) {
        BuyOrder o = OrderData.get(server).get(id);
        if (o == null || !refund(server, o, "order:" + id + ":staff")) {
            return false;
        }
        ExchangeDelivery.toMail(server, o.buyer(), List.of(), MailKind.SYSTEM,
                Texts.tr("exchange.orders.mail_cancelled", o.template().getHoverName()), "", 0);
        return true;
    }

    /** L'ordre n'est retiré que si l'argent restant a bien été rendu. */
    private static boolean refund(MinecraftServer server, BuyOrder o, String ref) {
        if (o.heldCents() > 0
                && !EconomyService.get(server).credit(o.buyer(), o.heldCents(), TxType.ORDER, ref).ok()) {
            return false;
        }
        OrderData.get(server).remove(o.id());
        return true;
    }

    public static void expire(MinecraftServer server, long now) {
        for (BuyOrder o : OrderData.get(server).all()) {
            if (o.expiresAt() <= now && refund(server, o, "order:" + o.id() + ":expired")) {
                Component name = o.template().getHoverName();
                ExchangeDelivery.toMail(server, o.buyer(), List.of(), MailKind.SYSTEM,
                        Texts.tr("exchange.orders.mail_expired", name), "", 0);
            }
        }
    }
}
