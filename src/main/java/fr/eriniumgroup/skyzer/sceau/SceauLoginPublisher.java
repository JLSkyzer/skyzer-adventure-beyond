package fr.eriniumgroup.skyzer.sceau;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.core.text.Formats;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.sceau.account.AccountStore;
import fr.eriniumgroup.skyzer.sceau.account.SceauAccount;
import fr.eriniumgroup.skyzer.sceau.login.PendingLogins;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Publie {@link SceauAuthenticatedEvent} pour chaque joueur qui entre : Sceau inactif, ou connexion vérifiée par lui. */
@Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID)
public final class SceauLoginPublisher {

    private SceauLoginPublisher() {}

    /** Si le Sceau est actif, la publication suit la vérification (issue lue sur le canal). */
    static boolean publishesOnLogin(boolean sceauActive) {
        return !sceauActive;
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) {
            return;
        }
        boolean active = SceauState.isOpen() && SceauState.activeFor(p.server, p.connection.connection);
        if (publishesOnLogin(active)) {
            MinecraftForge.EVENT_BUS.post(new SceauAuthenticatedEvent(p, false, false, false));
            return;
        }
        String how = p.connection.connection.channel().attr(PendingLogins.VERIFIED).get();
        if (how != null) {
            MinecraftForge.EVENT_BUS.post(new SceauAuthenticatedEvent(p, true, how.equals("new"), how.equals("session")));
            lastVisit(p);
        }
    }

    /** Quand ce compte a servi pour la dernière fois, et si quelqu'un a essayé d'y entrer depuis. */
    private static void lastVisit(ServerPlayer p) {
        Long previous = p.connection.connection.channel().attr(PendingLogins.PREVIOUS).get();
        AccountStore accounts = SceauState.get().accounts();
        SceauAccount a = accounts.byName(p.getGameProfile().getName()).orElse(null);
        if (previous == null || previous <= 0 || a == null) {
            return;
        }
        p.sendSystemMessage(Texts.tr("sceau.last_visit", Formats.duration(System.currentTimeMillis() - previous)).withStyle(ChatFormatting.GRAY));
        if (a.failures() > 0) {
            p.sendSystemMessage(Texts.tr("sceau.failures", a.failures()).withStyle(ChatFormatting.RED));
            accounts.put(a.withFailures(0));
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && SceauState.isOpen()) {
            SceauState.get().accounts().byName(p.getGameProfile().getName()).ifPresent(a ->
                    SceauState.get().accounts().put(a.seen(System.currentTimeMillis(), SceauState.ipOf(p.connection.connection))));
        }
    }
}
