package fr.eriniumgroup.skyzer.dev;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashSet;
import java.util.Set;

/** Accusés de réception de {@link FilmServer} : lus puis retirés de l'écran, pour que le film ne les montre pas. */
@Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID, value = Dist.CLIENT)
public final class FilmAcks {

    private static final Set<String> RECEIVED = new HashSet<>();

    private FilmAcks() {}

    static void expect(String name) {
        RECEIVED.remove(name);
    }

    static boolean received(String name) {
        return RECEIVED.contains(name);
    }

    @SubscribeEvent
    public static void onChat(ClientChatReceivedEvent.System e) {
        if (System.getProperty("skyzer.film") == null) {
            return;
        }
        String text = e.getMessage().getString();
        if (text.startsWith(FilmServer.ACK)) {
            RECEIVED.add(text.substring(FilmServer.ACK.length()));
            e.setCanceled(true);
        } else if (e.getMessage().getContents() instanceof TranslatableContents t) {
            // les messages du mod, reconnus à leur clé quelle que soit la langue du client
            RECEIVED.add("key:" + t.getKey());
        }
    }
}
