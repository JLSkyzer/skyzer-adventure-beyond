package fr.eriniumgroup.skyzer.exchange.common;

import fr.eriniumgroup.skyzer.economy.reward.ItemDelivery;
import fr.eriniumgroup.skyzer.mail.Mail;
import fr.eriniumgroup.skyzer.mail.MailKind;
import fr.eriniumgroup.skyzer.mail.MailService;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Remise d'objets des échanges : inventaire puis Relais postal (propriétaire de la règle : {@link ItemDelivery}). */
public final class ExchangeDelivery {

    private ExchangeDelivery() {}

    /** @return nombre d'objets partis au courrier. */
    public static int give(ServerPlayer p, ItemStack stack, MailKind kindIfFull, Component subject, String ref) {
        return giveAll(p, List.of(stack), kindIfFull, subject, ref);
    }

    /** Comme {@link #give}, pour plusieurs piles : un seul courrier pour tout le surplus. */
    public static int giveAll(ServerPlayer p, List<ItemStack> stacks, MailKind kindIfFull, Component subject, String ref) {
        List<ItemStack> split = split(stacks);
        return split.isEmpty() ? 0 : ItemDelivery.giveOrMail(p, split, kindIfFull, subject, ref);
    }

    /** Dépose un courrier au nom du système. Sans objet ni argent, c'est un simple avis. */
    public static void toMail(MinecraftServer server, UUID owner, List<ItemStack> items, MailKind kind, Component subject,
                              String body, long cents) {
        MailService.get(server).deliver(owner, Mail.create(kind, "Skyzer", subject, body, split(items), cents));
    }

    /** Piles ramenées à leur taille maximale (un stockage tiers peut en rendre de plus grosses). */
    public static List<ItemStack> split(List<ItemStack> stacks) {
        List<ItemStack> out = new ArrayList<>();
        for (ItemStack s : stacks) {
            ItemStack rest = s.copy();
            while (!rest.isEmpty()) {
                out.add(rest.split(Math.max(1, rest.getMaxStackSize())));
            }
        }
        return out;
    }

    /** Place libre pour cet objet dans les 36 cases principales. */
    public static int roomFor(Inventory inv, ItemStack stack) {
        int room = 0;
        for (ItemStack s : inv.items) {
            if (s.isEmpty()) {
                room += stack.getMaxStackSize();
            } else if (ItemStack.isSameItemSameTags(s, stack)) {
                room += Math.max(0, s.getMaxStackSize() - s.getCount());
            }
        }
        return room;
    }

    /** Objets des 36 cases principales qui correspondent. */
    public static long countMatching(Inventory inv, ItemStack template, boolean matchNbt) {
        long n = 0;
        for (ItemStack s : inv.items) {
            if (ItemMatcher.matches(template, matchNbt, s)) {
                n += s.getCount();
            }
        }
        return n;
    }

    /** Retire jusqu'à {@code amount} objets correspondants des 36 cases principales et les rend. */
    public static List<ItemStack> takeMatching(Inventory inv, ItemStack template, boolean matchNbt, long amount) {
        List<ItemStack> taken = new ArrayList<>();
        long left = amount;
        for (int i = 0; i < inv.items.size() && left > 0; i++) {
            ItemStack s = inv.items.get(i);
            if (ItemMatcher.matches(template, matchNbt, s)) {
                ItemStack part = s.split((int) Math.min(left, s.getCount()));
                left -= part.getCount();
                taken.add(part);
                if (s.isEmpty()) {
                    inv.items.set(i, ItemStack.EMPTY);
                }
            }
        }
        inv.setChanged();
        return taken;
    }
}
