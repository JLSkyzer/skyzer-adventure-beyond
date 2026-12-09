package fr.eriniumgroup.skyzer.economy.reward;

import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.mail.Mail;
import fr.eriniumgroup.skyzer.mail.MailKind;
import fr.eriniumgroup.skyzer.mail.MailService;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Livraison sans perte : dans l'inventaire tant qu'il y a de la place, le reste en un courrier. */
public final class ItemDelivery {

    private ItemDelivery() {}

    /** Nombre d'objets partis au courrier. */
    public static int giveOrMail(ServerPlayer p, List<ItemStack> stacks, MailKind kind, Component subject, String ref) {
        List<ItemStack> rest = new ArrayList<>();
        boolean creative = p.getAbilities().instabuild;
        p.getAbilities().instabuild = false; // en créatif, Inventory.add peut ne rien placer : piège connu
        try {
            for (ItemStack s : stacks) {
                ItemStack copy = s.copy();
                p.getInventory().add(copy);
                if (!copy.isEmpty()) {
                    rest.add(copy);
                }
            }
        } finally {
            p.getAbilities().instabuild = creative;
        }
        p.containerMenu.broadcastChanges();
        if (rest.isEmpty()) {
            return 0;
        }
        MailService.get(p.server).deliver(p.getUUID(), new Mail(UUID.randomUUID(), System.currentTimeMillis(), kind, "Skyzer",
                subject, ref, rest, 0));
        p.sendSystemMessage(Texts.tr("economy.reward.to_mail"));
        return rest.stream().mapToInt(ItemStack::getCount).sum();
    }
}
