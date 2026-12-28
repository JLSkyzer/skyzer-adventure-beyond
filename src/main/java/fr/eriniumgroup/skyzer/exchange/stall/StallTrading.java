package fr.eriniumgroup.skyzer.exchange.stall;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.economy.EconomyService;
import fr.eriniumgroup.skyzer.economy.Money;
import fr.eriniumgroup.skyzer.economy.TxType;
import fr.eriniumgroup.skyzer.exchange.ExchangeConfig;
import fr.eriniumgroup.skyzer.exchange.common.ExchangeDelivery;
import fr.eriniumgroup.skyzer.exchange.common.ExchangeMath;
import fr.eriniumgroup.skyzer.exchange.common.ItemMatcher;
import fr.eriniumgroup.skyzer.mail.MailKind;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;

import java.util.ArrayList;
import java.util.List;
import java.util.OptionalLong;
import java.util.UUID;

/**
 * Achat et rachat à l'Étal, en un seul appel sur le fil serveur : tous les contrôles d'abord (le stock est recompté au
 * clic), puis l'argent et les objets.
 */
public final class StallTrading {

    public enum Result {
        OK, CHANGED, BAD_REQUEST, OWN_STALL, NO_STORAGE, NO_STOCK, NO_FUNDS, OWNER_NO_FUNDS, NO_ITEMS, STORAGE_FULL, OVERFLOW, QUOTA, BUDGET
    }

    private StallTrading() {}

    private static String ref(StallBlockEntity be) {
        BlockPos p = be.getBlockPos();
        return "stall:" + be.getLevel().dimension().location() + ":" + p.getX() + "," + p.getY() + "," + p.getZ();
    }

    private static Result check(ServerPlayer p, StallBlockEntity be, int index, int lots, long revision, OfferMode mode) {
        if (!ExchangeConfig.enabled() || be.isRemoved() || be.owner() == null || !Guard.realPlayer(p)
                || !p.isAlive() || p.isSpectator()
                || !Guard.near(p, be.getLevel().dimension(), be.getBlockPos(), 8.0)
                || !Guard.between(lots, 1, ExchangeConfig.stallMaxLots())) {
            return Result.BAD_REQUEST;
        }
        if (revision != be.revision()) {
            return Result.CHANGED;
        }
        if (index < 0 || index >= be.offers().size() || be.offers().get(index).mode() != mode) {
            return Result.BAD_REQUEST;
        }
        return be.owner().equals(p.getUUID()) ? Result.OWN_STALL : Result.OK;
    }

    /** Le visiteur achète {@code lots} lots : l'argent va au propriétaire, même hors ligne. */
    public static Result buy(ServerPlayer p, StallBlockEntity be, int index, int lots, long revision) {
        Result r = check(p, be, index, lots, revision, OfferMode.SELL);
        if (r != Result.OK) {
            return r;
        }
        StallOffer offer = be.offers().get(index);
        OptionalLong total = ExchangeMath.total(lots, offer.pricePerLotCents());
        if (total.isEmpty()) {
            return Result.BAD_REQUEST;
        }
        IItemHandler storage = be.linkedHandler().orElse(null);
        if (storage == null) {
            return Result.NO_STORAGE;
        }
        long need = (long) lots * offer.lotSize();
        if (available(storage, offer, need) < need) {
            return Result.NO_STOCK;
        }
        EconomyService eco = EconomyService.get(p.server);
        UUID owner = be.owner();
        long cents = total.getAsLong();
        if (eco.balance(p.getUUID()) < cents) {
            return Result.NO_FUNDS;
        }
        if (!eco.transfer(p.getUUID(), owner, cents, TxType.ETAL, ref(be)).ok()) {
            return Result.OVERFLOW;
        }
        List<ItemStack> taken = new ArrayList<>();
        long got = extract(storage, offer, need, taken);
        if (got < need) {
            // Un stockage tiers a rendu moins qu'annoncé : la part manquante est remboursée, arrondie pour l'acheteur.
            long refund = got == 0 ? cents : Math.min(cents, (cents * (need - got) + need - 1) / need);
            eco.transfer(owner, p.getUUID(), refund, TxType.ETAL, ref(be) + ":refund");
            cents -= refund;
            SkyzerBeyond.LOGGER.warn("[skyzer_beyond] {}: the storage returned {} items out of {}", ref(be), got, need);
        }
        eco.handled(p, -cents);
        if (got == 0) {
            return Result.NO_STOCK;
        }
        ExchangeDelivery.giveAll(p, taken, MailKind.DELIVERY, Texts.tr("exchange.stall.mail_purchase"), ref(be));
        be.dealt(index, p.getGameProfile().getName(), got, cents);
        StallSales.record(p, be, offer, got, cents);
        be.publish();
        return Result.OK;
    }

    /** Le visiteur vend {@code lots} lots à l'Étal : le propriétaire paie, le stockage reçoit. */
    public static Result sell(ServerPlayer p, StallBlockEntity be, int index, int lots, long revision) {
        Result r = check(p, be, index, lots, revision, OfferMode.BUY);
        if (r != Result.OK) {
            return r;
        }
        StallOffer offer = be.offers().get(index);
        OptionalLong total = ExchangeMath.total(lots, offer.pricePerLotCents());
        if (total.isEmpty()) {
            return Result.BAD_REQUEST;
        }
        if (lots > offer.lotsWanted()) {
            return Result.QUOTA;
        }
        if (total.getAsLong() > be.budgetLeft()) {
            return Result.BUDGET;
        }
        IItemHandler storage = be.linkedHandler().orElse(null);
        if (storage == null) {
            return Result.NO_STORAGE;
        }
        long need = (long) lots * offer.lotSize();
        if (ExchangeDelivery.countMatching(p.getInventory(), offer.template(), offer.matchNbt()) < need) {
            return Result.NO_ITEMS;
        }
        if (!fits(storage, p, offer, need)) {
            return Result.STORAGE_FULL;
        }
        EconomyService eco = EconomyService.get(p.server);
        UUID owner = be.owner();
        long cents = total.getAsLong();
        if (eco.balance(owner) < cents) {
            return Result.OWNER_NO_FUNDS;
        }
        if (eco.balance(p.getUUID()) > Money.MAX_CENTS - cents) {
            return Result.OVERFLOW;
        }
        List<ItemStack> taken = ExchangeDelivery.takeMatching(p.getInventory(), offer.template(), offer.matchNbt(), need);
        List<ItemStack> refused = new ArrayList<>();
        long inserted = 0;
        for (ItemStack s : taken) {
            int count = s.getCount();
            ItemStack rest = ItemHandlerHelper.insertItemStacked(storage, s, false);
            inserted += count - rest.getCount();
            if (!rest.isEmpty()) {
                refused.add(rest);
            }
        }
        long paid = inserted >= need ? cents : cents * inserted / need;
        if (paid > 0) {
            eco.transfer(owner, p.getUUID(), paid, TxType.ETAL, ref(be));
            eco.handled(p, paid);
        }
        ExchangeDelivery.giveAll(p, refused, MailKind.DELIVERY, Texts.tr("exchange.stall.mail_returned"), ref(be));
        p.containerMenu.broadcastChanges();
        if (inserted == 0) {
            return Result.STORAGE_FULL;
        }
        be.dealt(index, p.getGameProfile().getName(), -inserted, paid);
        StallSales.record(p, be, offer, -inserted, paid);
        be.publish();
        return Result.OK;
    }

    /** Simulation d'extraction : ce que le stockage donnerait, sans rien changer. */
    private static long available(IItemHandler h, StallOffer offer, long need) {
        long got = 0;
        for (int i = 0; i < h.getSlots() && got < need; i++) {
            ItemStack in = h.getStackInSlot(i);
            if (!ItemMatcher.matches(offer.template(), offer.matchNbt(), in)) {
                continue;
            }
            // Un tiroir annonce plus qu'une pile mais n'en rend qu'une à la fois.
            if (!h.extractItem(i, (int) Math.min(need - got, in.getCount()), true).isEmpty()) {
                got += Math.min(need - got, in.getCount());
            }
        }
        return got;
    }

    private static long extract(IItemHandler h, StallOffer offer, long need, List<ItemStack> out) {
        long got = 0;
        for (int i = 0; i < h.getSlots() && got < need; i++) {
            while (got < need) {
                ItemStack in = h.getStackInSlot(i);
                if (!ItemMatcher.matches(offer.template(), offer.matchNbt(), in)) {
                    break;
                }
                ItemStack part = h.extractItem(i, (int) Math.min(need - got, in.getCount()), false);
                if (part.isEmpty()) {
                    break;
                }
                got += part.getCount();
                out.add(part.copy());
            }
        }
        return got;
    }

    /** Simulation d'insertion des objets du vendeur, regroupés par variante pour ne pas compter deux fois une case. */
    private static boolean fits(IItemHandler h, ServerPlayer p, StallOffer offer, long need) {
        List<ItemStack> groups = new ArrayList<>();
        long left = need;
        for (ItemStack s : p.getInventory().items) {
            if (left <= 0) {
                break;
            }
            if (!ItemMatcher.matches(offer.template(), offer.matchNbt(), s)) {
                continue;
            }
            int n = (int) Math.min(left, s.getCount());
            left -= n;
            ItemStack group = groups.stream().filter(g -> ItemStack.isSameItemSameTags(g, s)).findFirst().orElse(null);
            if (group == null) {
                groups.add(s.copyWithCount(n));
            } else {
                group.grow(n);
            }
        }
        return groups.stream().allMatch(g -> ItemHandlerHelper.insertItemStacked(h, g.copy(), true).isEmpty());
    }
}
