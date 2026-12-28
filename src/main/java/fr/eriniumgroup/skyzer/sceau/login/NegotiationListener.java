package fr.eriniumgroup.skyzer.sceau.login;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.core.text.Formats;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.sceau.SceauConfig;
import fr.eriniumgroup.skyzer.sceau.SceauPerms;
import fr.eriniumgroup.skyzer.sceau.SceauState;
import fr.eriniumgroup.skyzer.sceau.policy.SceauGate;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerNegotiationEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.server.ServerLifecycleHooks;
import org.apache.logging.log4j.LogManager;

import java.util.concurrent.CompletableFuture;

/** Retient la connexion pendant la négociation Forge tant que le Sceau n'a pas tranché. */
@Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID)
public final class NegotiationListener {

    private NegotiationListener() {}

    static Component reasonFor(SceauGate.Decision d) {
        return switch (d.outcome()) {
            case REFUSE_STORE_BROKEN -> Texts.tr("sceau.kick.store_broken");
            case REFUSE_INVALID_NAME -> Texts.tr("sceau.kick.invalid_name");
            case REFUSE_IP_LOCKED -> Texts.tr("sceau.kick.ip_locked", Formats.duration(d.lockRemainingMillis()));
            case REFUSE_NAME_CASE -> Texts.tr("sceau.kick.name_case", d.registeredName());
            case REFUSE_TOO_MANY_ACCOUNTS -> Texts.tr("sceau.kick.too_many_accounts");
            case REFUSE_NO_CODE -> Texts.tr("sceau.kick.no_code");
            // deux inscriptions au même instant : la première a pris le pseudo
            case ASK_LOGIN, ACCEPT_SESSION -> Texts.tr("sceau.kick.name_taken");
            default -> Texts.tr("sceau.kick.cancelled");
        };
    }

    @SubscribeEvent
    public static void onNegotiation(PlayerNegotiationEvent e) {
        var server = ServerLifecycleHooks.getCurrentServer();
        Connection c = e.getConnection();
        if (server == null || !SceauState.isOpen() || !SceauState.activeFor(server, c)) {
            return;
        }
        SceauState st = SceauState.get();
        String ip = SceauState.ipOf(c);
        String name = e.getProfile().getName();
        long now = System.currentTimeMillis();
        var acct = st.accounts().byName(name);
        SceauGate.Decision d = SceauGate.decide(name, ip, now, acct, st.accounts().countByRegistrationIp(ip),
                SceauPerms.bypassIpLimit(server, e.getProfile()), st.lock(ip, name), st.accounts().broken(), SceauConfig.rules());
        LogManager.getLogger("skyzer-sceau").info("Sceau: {} decision {} from {}", name, d.outcome(), ip);
        switch (d.outcome()) {
            case ACCEPT_SESSION -> {
                c.channel().attr(PendingLogins.PREVIOUS).set(acct.orElseThrow().lastSeenAt());
                c.channel().attr(PendingLogins.VERIFIED).set("session");
            }
            case ASK_LOGIN, ASK_REGISTER, ASK_RESET -> {
                if (PendingLogins.get().waiting(ip) >= SceauConfig.MAX_PENDING_PER_IP.get()) {
                    LoginRefusal.refuse(c, Texts.tr("sceau.kick.too_many_pending"));
                    e.enqueueWork(new CompletableFuture<Void>());
                    return;
                }
                CompletableFuture<Void> f = new CompletableFuture<>();
                e.enqueueWork(f);
                PendingLogins.get().start(c, e.getProfile(), d, f);
            }
            default -> {
                LoginRefusal.refuse(c, reasonFor(d));
                // Jamais complétée : terminer la négociation ferait entrer le joueur avant la coupure.
                e.enqueueWork(new CompletableFuture<Void>());
            }
        }
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent e) {
        if (e.phase == TickEvent.Phase.END && SceauState.isOpen()) {
            PendingLogins.get().tick(System.currentTimeMillis());
        }
    }
}
