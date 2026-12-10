package fr.eriniumgroup.skyzer.spawn.welcome;

import fr.eriniumgroup.skyzer.sceau.SceauAuthenticatedEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.ArrayList;
import java.util.List;

/** Ouvre l'accueil à la première connexion après le Sceau (jamais sur la simple entrée) : 40 ticks plus tard, le temps de charger le client. */
public final class WelcomeEvents {

    private static final int DELAY = 40;
    private record Pending(ServerPlayer player, long due) {}
    private static final List<Pending> PENDING = new ArrayList<>();

    private WelcomeEvents() {}

    @SubscribeEvent
    public static void onAuthenticated(SceauAuthenticatedEvent e) {
        ServerPlayer p = e.getPlayer();
        if (WelcomeSeen.get(p.server).markFirst(p.getUUID())) {
            synchronized (PENDING) {
                PENDING.add(new Pending(p, p.server.overworld().getGameTime() + DELAY));
            }
        }
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END) {
            return;
        }
        long now = e.getServer().overworld().getGameTime();
        List<ServerPlayer> due = new ArrayList<>();
        synchronized (PENDING) {
            PENDING.removeIf(p -> {
                // jamais par-dessus un menu ouvert (échange, coffre) : l'accueil le fermerait, il attend
                if (p.player().hasDisconnected()) {
                    return true;
                }
                if (p.due() <= now && p.player().containerMenu == p.player().inventoryMenu) {
                    due.add(p.player());
                    return true;
                }
                return false;
            });
        }
        due.forEach(p -> WelcomeScreen.open(p, null));
    }
}
