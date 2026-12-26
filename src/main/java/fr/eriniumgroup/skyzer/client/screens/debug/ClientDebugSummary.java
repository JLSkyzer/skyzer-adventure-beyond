package fr.eriniumgroup.skyzer.client.screens.debug;

import fr.eriniumgroup.skyzer.client.screens.tab.PlayerListHud;
import fr.eriniumgroup.skyzer.screens.ScreensClientConfig;
import fr.eriniumgroup.skyzer.screens.debug.DebugSummary;
import fr.eriniumgroup.skyzer.screens.debug.DebugSummaryNet;
import fr.eriniumgroup.skyzer.screens.tab.TabStatusNet;
import net.minecraft.client.Minecraft;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.TickEvent;

import java.util.Optional;

/** Demande le résumé une fois par seconde, seulement quand le F3 ou la liste des joueurs l'affiche. */
public final class ClientDebugSummary {

    private static final int PERIOD_TICKS = 20;

    private static DebugSummary latest;
    private static int ticks = PERIOD_TICKS;

    private ClientDebugSummary() {}

    public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.getConnection() == null
                || !ScreensClientConfig.get(ScreensClientConfig.ENABLED)
                || !(PlayerListHud.showing() || mc.options.renderDebug && ScreensClientConfig.get(ScreensClientConfig.F3_CARDS))) {
            ticks = PERIOD_TICKS;
            return;
        }
        if (++ticks >= PERIOD_TICKS) {
            ticks = 0;
            DebugSummaryNet.requestFromClient();
            if (PlayerListHud.showing()) {
                TabStatusNet.requestFromClient();
            }
        }
    }

    public static void receive(DebugSummary summary) {
        latest = summary;
    }

    public static void logout(ClientPlayerNetworkEvent.LoggingOut e) {
        latest = null;
    }

    public static Optional<DebugSummary> latest() {
        return Optional.ofNullable(latest);
    }
}
