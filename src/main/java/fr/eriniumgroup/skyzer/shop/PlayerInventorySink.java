package fr.eriniumgroup.skyzer.shop;

import fr.eriniumgroup.skyzer.mail.Mail;
import fr.eriniumgroup.skyzer.mail.MailKind;
import fr.eriniumgroup.skyzer.mail.MailService;
import fr.eriniumgroup.skyzer.core.text.Texts;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Inventaire d'un joueur. {@code canAccept} simule sur une copie des 36 cases ; {@code accept} insère avec
 * {@code instabuild} coupé (en créatif, {@code Inventory.add} détruit ce qui ne rentre pas), et ce qui resterait malgré
 * tout part au Relais postal plutôt que d'être perdu.
 */
public final class PlayerInventorySink implements ItemSink {

    private final ServerPlayer player;

    public PlayerInventorySink(ServerPlayer player) {
        this.player = player;
    }

    @Override
    public boolean canAccept(List<ItemStack> stacks) {
        List<ItemStack> slots = new ArrayList<>();
        for (ItemStack s : player.getInventory().items) {
            slots.add(s.copy());
        }
        for (ItemStack in : stacks) {
            int left = in.getCount();
            for (ItemStack slot : slots) {
                if (left > 0 && !slot.isEmpty() && ItemStack.isSameItemSameTags(slot, in) && slot.getCount() < slot.getMaxStackSize()) {
                    int moved = Math.min(left, slot.getMaxStackSize() - slot.getCount());
                    slot.grow(moved);
                    left -= moved;
                }
            }
            for (int i = 0; i < slots.size() && left > 0; i++) {
                if (slots.get(i).isEmpty()) {
                    int moved = Math.min(left, in.getMaxStackSize());
                    ItemStack placed = in.copy();
                    placed.setCount(moved);
                    slots.set(i, placed);
                    left -= moved;
                }
            }
            if (left > 0) {
                return false;
            }
        }
        return true;
    }

    @Override
    public void accept(List<ItemStack> stacks) {
        boolean creative = player.getAbilities().instabuild;
        List<ItemStack> overflow = new ArrayList<>();
        try {
            player.getAbilities().instabuild = false;
            for (ItemStack s : stacks) {
                ItemStack copy = s.copy();
                player.getInventory().add(copy);
                if (!copy.isEmpty()) {
                    overflow.add(copy);
                }
            }
        } finally {
            player.getAbilities().instabuild = creative;
        }
        if (!overflow.isEmpty()) {
            MailService.get(player.server).deliver(player.getUUID(), Mail.create(MailKind.DELIVERY,
                    "Comptoir", Texts.tr("shop.mail.overflow"), "", overflow, 0));
        }
    }
}
