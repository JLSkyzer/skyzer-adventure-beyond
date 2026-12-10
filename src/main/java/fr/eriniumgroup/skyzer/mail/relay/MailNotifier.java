package fr.eriniumgroup.skyzer.mail.relay;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.mail.MailService;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Signale en jeu un courrier arrivé depuis le dernier passage, et met à jour la boîte ouverte. */
@Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID)
public final class MailNotifier {

    private static final Map<UUID, Integer> SEEN = new HashMap<>();

    private MailNotifier() {}

    public static void check(ServerPlayer p) {
        int unread = MailService.get(p.server).unread(p.getUUID());
        Integer before = SEEN.put(p.getUUID(), unread);
        if (before == null || unread <= before) {
            return;
        }
        p.sendSystemMessage(Texts.tr("mail.new", unread));
        if (p.containerMenu instanceof MailMenu menu) {
            MailWebActions.push(p, menu);
        }
    }

    /** L'avis de connexion compte déjà les courriers présents : la référence part de là. */
    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            SEEN.put(p.getUUID(), MailService.get(p.server).unread(p.getUUID()));
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        SEEN.remove(e.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent e) {
        if (e.phase == TickEvent.Phase.END && e.getServer().getTickCount() % PostalConfig.notifyTicks() == 0) {
            e.getServer().getPlayerList().getPlayers().forEach(MailNotifier::check);
        }
    }
}
