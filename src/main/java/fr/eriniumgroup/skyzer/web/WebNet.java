package fr.eriniumgroup.skyzer.web;

import com.google.gson.JsonObject;
import fr.eriniumgroup.skyzer.web.packet.S2CWebClose;
import fr.eriniumgroup.skyzer.web.packet.S2CWebOpen;
import fr.eriniumgroup.skyzer.web.packet.S2CWebPatch;
import fr.eriniumgroup.skyzer.web.packet.S2CWebPurse;
import fr.eriniumgroup.skyzer.web.packet.S2CWebState;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraftforge.network.NetworkHooks;

import javax.annotation.Nullable;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Envoi des écrans web aux joueurs. Règle (§16) : un état complet à l'ouverture, des différences ensuite
 * ({@link #patch}) ; {@link #push} (état complet) seulement quand l'essentiel de l'état change.
 */
public final class WebNet {

    /** Bourse du joueur, donnée par l'économie ; toutes les pages la montrent. */
    private static volatile Function<ServerPlayer, String> purse = p -> "";
    /** Une page a reçu quelque chose depuis le début de l'action en cours (fil du serveur). */
    private static boolean answered;

    private WebNet() {}

    static void listen() {
        answered = false;
    }

    static boolean answered() {
        return answered;
    }

    public static void setPurse(Function<ServerPlayer, String> source) {
        purse = source;
    }

    private static void sendPurse(ServerPlayer p, boolean always) {
        answered |= always; // une ouverture
        String text = purse.apply(p);
        if (WebSessions.purseChanged(p, text) || always) {
            WebSetup.PACKETS.send(p, new S2CWebPurse(text));
        }
    }

    public static void open(ServerPlayer p, String screen, JsonObject init, @Nullable BlockPos pos) {
        requireDeclared(screen);
        // Une page seule remplace chez le client un écran hybride, dont le menu doit aussi être fermé ici.
        if (p.containerMenu instanceof HybridMenu) {
            p.doCloseContainer(); // le client ferme le sien en ouvrant la page : pas d'éclair entre les deux
        }
        WebSessions.open(p, screen, pos);
        sendPurse(p, true);
        WebSetup.PACKETS.send(p, new S2CWebOpen(screen, init.toString(), pos));
    }

    /** Ouvre un menu (écran hybride : vraies cases + page) puis donne son état initial à la page. */
    public static void openMenu(ServerPlayer p, MenuProvider provider, Consumer<FriendlyByteBuf> extra, String screen,
                                JsonObject init, @Nullable BlockPos pos) {
        requireDeclared(screen);
        NetworkHooks.openScreen(p, provider, extra);
        WebSessions.open(p, screen, pos);
        sendPurse(p, true);
        WebSetup.PACKETS.send(p, new S2CWebOpen(screen, init.toString(), pos));
    }

    /** État complet, ignoré si l'écran n'est pas la session courante du joueur. */
    public static void push(ServerPlayer p, String screen, JsonObject state) {
        if (isCurrent(p, screen)) {
            answered = true;
            WebSetup.PACKETS.send(p, new S2CWebState(screen, state.toString()));
            sendPurse(p, false);
        }
    }

    /** Différence (JSON Merge Patch) ; un patch vide n'envoie rien. */
    public static void patch(ServerPlayer p, String screen, JsonObject mergePatch) {
        if (mergePatch.size() == 0 || !isCurrent(p, screen)) {
            return;
        }
        answered = true;
        WebSetup.PACKETS.send(p, new S2CWebPatch(screen, mergePatch.toString()));
        sendPurse(p, false);
    }

    public static void close(ServerPlayer p, String screen) {
        WebSessions.close(p, screen);
        answered = true;
        WebSetup.PACKETS.send(p, new S2CWebClose(screen));
    }

    private static boolean isCurrent(ServerPlayer p, String screen) {
        return WebSessions.current(p).filter(screen::equals).isPresent();
    }

    private static void requireDeclared(String screen) {
        if (!WebScreens.isDeclared(screen)) {
            throw new IllegalArgumentException("undeclared web screen: " + screen);
        }
    }
}
