package fr.eriniumgroup.skyzer.spawn.event;

import fr.eriniumgroup.skyzer.core.text.Formats;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.essentials.world.BroadcastEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** Informations du Pylône : liste des événements et dernière annonce du staff (gardée 5 minutes, particules « en cours » pendant 10 s). */
public final class PylonInfo {

    private static final long KEEP_TICKS = 5 * 60 * 20L, SHOW_TICKS = 10 * 20L;
    private static volatile Component lastMessage;
    private static volatile long lastTick = Long.MIN_VALUE;

    private PylonInfo() {}

    @SubscribeEvent
    public static void onBroadcast(BroadcastEvent e) {
        lastMessage = e.message();
        lastTick = e.gameTime();
    }

    public static Component lastAnnouncement(long now) {
        return lastMessage != null && now - lastTick <= KEEP_TICKS ? lastMessage : null;
    }

    static boolean announcingRunning(long now) {
        return lastMessage != null && now - lastTick <= SHOW_TICKS;
    }

    public static void resetForTests() {
        lastMessage = null;
        lastTick = Long.MIN_VALUE;
    }

    public static void send(ServerPlayer p) {
        long now = p.server.overworld().getGameTime();
        var statuses = WorldEventRegistry.statuses(p.server);
        p.sendSystemMessage(Texts.tr("event.header"));
        if (statuses.isEmpty()) {
            p.sendSystemMessage(Texts.tr("event.none"));
        }
        for (WorldEventStatus s : statuses) {
            String key = "skyzer_beyond.event." + s.id().substring(s.id().indexOf(':') + 1);
            p.sendSystemMessage(Texts.tr("event.entry", Component.translatable(key), s.state().name(),
                    s.ticksUntilStart() > 0 ? Formats.duration(s.ticksUntilStart() * 50) : Texts.tr("event.no_schedule")));
        }
        Component last = lastAnnouncement(now);
        if (last != null) {
            p.sendSystemMessage(Texts.tr("event.last_announcement", last));
        }
    }
}
