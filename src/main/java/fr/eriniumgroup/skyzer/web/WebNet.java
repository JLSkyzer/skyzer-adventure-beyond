package fr.eriniumgroup.skyzer.web;

import com.google.gson.JsonObject;
import fr.eriniumgroup.skyzer.web.packet.S2CWebClose;
import fr.eriniumgroup.skyzer.web.packet.S2CWebOpen;
import fr.eriniumgroup.skyzer.web.packet.S2CWebPatch;
import fr.eriniumgroup.skyzer.web.packet.S2CWebState;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraftforge.network.NetworkHooks;

import javax.annotation.Nullable;
import java.util.function.Consumer;

/**
 * Envoi des écrans web aux joueurs. Règle (§16) : un état complet à l'ouverture, des différences ensuite
 * ({@link #patch}) ; {@link #push} (état complet) seulement quand l'essentiel de l'état change.
 */
public final class WebNet {

    private WebNet() {}

    public static void open(ServerPlayer p, String screen, JsonObject init, @Nullable BlockPos pos) {
        requireDeclared(screen);
        // Une page seule remplace chez le client un écran hybride, dont le menu doit aussi être fermé ici.
        if (p.containerMenu instanceof HybridMenu) {
            p.closeContainer();
        }
        WebSessions.open(p, screen, pos);
        WebSetup.PACKETS.send(p, new S2CWebOpen(screen, init.toString(), pos));
    }

    /** Ouvre un menu (écran hybride : vraies cases + page) puis donne son état initial à la page. */
    public static void openMenu(ServerPlayer p, MenuProvider provider, Consumer<FriendlyByteBuf> extra, String screen,
                                JsonObject init, @Nullable BlockPos pos) {
        requireDeclared(screen);
        NetworkHooks.openScreen(p, provider, extra);
        WebSessions.open(p, screen, pos);
        WebSetup.PACKETS.send(p, new S2CWebOpen(screen, init.toString(), pos));
    }

    /** État complet, ignoré si l'écran n'est pas la session courante du joueur. */
    public static void push(ServerPlayer p, String screen, JsonObject state) {
        if (isCurrent(p, screen)) {
            WebSetup.PACKETS.send(p, new S2CWebState(screen, state.toString()));
        }
    }

    /** Différence (JSON Merge Patch) ; un patch vide n'envoie rien. */
    public static void patch(ServerPlayer p, String screen, JsonObject mergePatch) {
        if (mergePatch.size() == 0 || !isCurrent(p, screen)) {
            return;
        }
        WebSetup.PACKETS.send(p, new S2CWebPatch(screen, mergePatch.toString()));
    }

    public static void close(ServerPlayer p, String screen) {
        WebSessions.close(p, screen);
        WebSetup.PACKETS.send(p, new S2CWebClose(screen));
    }

    private static boolean isCurrent(ServerPlayer p, String screen) {
        return WebSessions.current(p).filter(screen::equals).isPresent();
    }

    private static void requireDeclared(String screen) {
        if (!WebScreens.isDeclared(screen)) {
            throw new IllegalArgumentException("écran web non déclaré : " + screen);
        }
    }
}
