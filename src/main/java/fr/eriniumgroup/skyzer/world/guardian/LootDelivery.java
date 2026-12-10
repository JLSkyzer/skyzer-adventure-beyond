package fr.eriniumgroup.skyzer.world.guardian;

import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.economy.reward.ItemDelivery;
import fr.eriniumgroup.skyzer.mail.Mail;
import fr.eriniumgroup.skyzer.mail.MailKind;
import fr.eriniumgroup.skyzer.mail.MailService;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.UUID;

/** Remise du butin d'un combat : inventaire du joueur vivant et connecté, sinon Relais postal. */
public final class LootDelivery {

    private LootDelivery() {}

    public static void give(MinecraftServer server, UUID player, List<ItemStack> items, Component subject) {
        if (items.stream().allMatch(ItemStack::isEmpty)) {
            return;
        }
        ServerPlayer p = server.getPlayerList().getPlayer(player);
        // un mort devant son écran de réapparition perdrait ce qu'on met dans son inventaire
        if (p != null && p.isAlive()) {
            ItemDelivery.giveOrMail(p, items, MailKind.REWARD, subject, "guardian");
        } else {
            MailService.get(server).deliver(player, Mail.create(MailKind.REWARD,
                    Texts.tr("guardian.mail.sender").getString(), subject, "", items, 0));
        }
    }
}
