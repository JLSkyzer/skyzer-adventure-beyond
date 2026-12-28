package fr.eriniumgroup.skyzer.client.chronicles;

import com.mojang.blaze3d.platform.InputConstants;
import fr.eriniumgroup.skyzer.client.exchange.ItemSearchScreen;
import fr.eriniumgroup.skyzer.client.web.WebScreenRegistry;
import fr.eriniumgroup.skyzer.web.WebActionRouter;
import fr.eriniumgroup.skyzer.web.WebSetup;
import fr.eriniumgroup.skyzer.web.packet.C2SWebAction;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import org.lwjgl.glfw.GLFW;

/** Touche « Ouvrir les Chroniques » (K) : le client demande, le serveur ouvre. */
public final class ChroniclesKeys {

    public static final KeyMapping OPEN_BOOK = new KeyMapping("key.skyzer_beyond.open_book", InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_K, "key.categories.skyzer_beyond");

    private ChroniclesKeys() {}

    public static void init(IEventBus modBus) {
        modBus.addListener((RegisterKeyMappingsEvent e) -> e.register(OPEN_BOOK));
        modBus.addListener((RegisterGuiOverlaysEvent e) -> e.registerAboveAll("followed_quest", FollowOverlay::render));
        MinecraftForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> FollowOverlay.clear());
        WebScreenRegistry.register("chronicles_editor", ItemSearchScreen::new);
        MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent e) -> {
            if (e.phase != TickEvent.Phase.END) {
                return;
            }
            while (OPEN_BOOK.consumeClick()) {
                Minecraft mc = Minecraft.getInstance();
                if (mc.screen == null && mc.getConnection() != null) {
                    WebSetup.PACKETS.sendToServer(new C2SWebAction("book", WebActionRouter.KIT_OPEN, "{}"));
                }
            }
        });
    }
}
