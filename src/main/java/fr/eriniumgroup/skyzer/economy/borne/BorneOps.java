package fr.eriniumgroup.skyzer.economy.borne;

import fr.eriniumgroup.skyzer.economy.*;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Dépôt et retrait d'Éclats sur n'importe quel conteneur : atomiques, jamais de perte ni de duplication. */
public final class BorneOps {

    public record DepositResult(long cents, int items) {}

    public enum WithdrawResult { OK, INVALID_AMOUNT, NOT_REPRESENTABLE, INSUFFICIENT_FUNDS, NO_SPACE }

    private BorneOps() {}

    /** Somme la monnaie des cases {@code 0..slots-1}, vérifie le plafond, retire puis crédite en une seule écriture. */
    public static DepositResult depositAll(EconomyService e, UUID who, Container inv, int slots, String ref) {
        long total = 0;
        int items = 0;
        for (int i = 0; i < slots; i++) {
            ItemStack s = inv.getItem(i);
            if (Currency.isCurrency(s)) {
                total += Currency.valueOf(s);
                items += s.getCount();
            }
        }
        if (total <= 0 || e.balance(who) > Money.MAX_CENTS - total) {
            return new DepositResult(0, 0);
        }
        TxResult r = e.credit(who, total, TxType.DEPOSIT, ref);
        if (!r.ok()) {
            return new DepositResult(0, 0);
        }
        for (int i = 0; i < slots; i++) {
            if (Currency.isCurrency(inv.getItem(i))) {
                inv.setItem(i, ItemStack.EMPTY);
            }
        }
        inv.setChanged();
        return new DepositResult(total, items);
    }

    public static WithdrawResult withdraw(EconomyService e, UUID who, long cents, Container inv, int slots, String ref) {
        if (cents <= 0) {
            return WithdrawResult.INVALID_AMOUNT;
        }
        if (!Currency.representable(cents)) {
            return WithdrawResult.NOT_REPRESENTABLE;
        }
        if (e.balance(who) < cents) {
            return WithdrawResult.INSUFFICIENT_FUNDS;
        }
        List<ItemStack> stacks = Currency.change(cents);
        if (!fits(inv, slots, stacks)) {
            return WithdrawResult.NO_SPACE;
        }
        if (!e.debit(who, cents, TxType.WITHDRAW, ref).ok()) {
            return WithdrawResult.INSUFFICIENT_FUNDS;
        }
        for (ItemStack s : stacks) {
            place(inv, slots, s.copy());
        }
        inv.setChanged();
        return WithdrawResult.OK;
    }

    /** Simulation sur une copie : fusion dans les piles existantes, puis cases vides. */
    public static boolean fits(Container inv, int slots, List<ItemStack> stacks) {
        SimpleContainer copy = new SimpleContainer(slots);
        for (int i = 0; i < slots; i++) {
            copy.setItem(i, inv.getItem(i).copy());
        }
        for (ItemStack s : stacks) {
            if (!place(copy, slots, s.copy())) {
                return false;
            }
        }
        return true;
    }

    private static boolean place(Container inv, int slots, ItemStack s) {
        for (int i = 0; i < slots && !s.isEmpty(); i++) {
            ItemStack in = inv.getItem(i);
            if (!in.isEmpty() && ItemStack.isSameItemSameTags(in, s) && in.getCount() < in.getMaxStackSize()) {
                int add = Math.min(s.getCount(), in.getMaxStackSize() - in.getCount());
                in.grow(add);
                s.shrink(add);
            }
        }
        for (int i = 0; i < slots && !s.isEmpty(); i++) {
            if (inv.getItem(i).isEmpty()) {
                inv.setItem(i, s.copy());
                s.setCount(0);
            }
        }
        return s.isEmpty();
    }

    /** Pour les tests : liste des piles d'un conteneur. */
    static List<ItemStack> contents(Container c, int slots) {
        List<ItemStack> l = new ArrayList<>();
        for (int i = 0; i < slots; i++) {
            l.add(c.getItem(i));
        }
        return l;
    }
}
