package fr.eriniumgroup.skyzer.mail;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.core.text.Texts;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Notification « N courriers » à la connexion. */
@Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID)
public final class MailEvents {

    private MailEvents() {}

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            int n = MailService.get(p.server).unread(p.getUUID());
            if (n > 0) {
                p.sendSystemMessage(Texts.tr("mail.unread", n));
            }
        }
    }
}
