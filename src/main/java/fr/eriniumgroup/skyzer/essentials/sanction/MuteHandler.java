package fr.eriniumgroup.skyzer.essentials.sanction;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.core.text.Formats;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.essentials.EssentialsConfig;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.CommandEvent;
import net.minecraftforge.event.ServerChatEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Optional;

/** Un joueur muet ne parle plus (chat) et ne contourne pas par les commandes de message. */
@Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID)
public final class MuteHandler {

    private MuteHandler() {}

    /** Vrai (et le joueur est prévenu) s'il est muet. Sert aussi à la discussion d'Équipage. */
    public static boolean deny(ServerPlayer p) {
        Optional<Sanction> m = SanctionService.get(p.server).activeMute(p.getUUID(), System.currentTimeMillis());
        if (m.isEmpty()) {
            return false;
        }
        long left = m.get().expiresAt() == 0 ? -1 : m.get().expiresAt() - System.currentTimeMillis();
        p.sendSystemMessage(left < 0 ? Texts.tr("essentials.sanction.muted_forever", m.get().reason())
                : Texts.tr("essentials.sanction.muted", m.get().reason(), Formats.duration(left)));
        return true;
    }

    @SubscribeEvent
    public static void onChat(ServerChatEvent e) {
        if (deny(e.getPlayer())) {
            e.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onCommand(CommandEvent e) {
        if (!(e.getParseResults().getContext().getSource().getEntity() instanceof ServerPlayer p)) {
            return;
        }
        String line = e.getParseResults().getReader().getString().strip();
        if (line.startsWith("/")) {
            line = line.substring(1);
        }
        String root = line.split(" ", 2)[0].toLowerCase();
        if (EssentialsConfig.MUTE_BLOCKED.get().contains(root) && deny(p)) {
            e.setCanceled(true);
        }
    }
}
