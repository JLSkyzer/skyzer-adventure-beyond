package fr.eriniumgroup.skyzer.client.web;

import com.mojang.blaze3d.platform.InputConstants;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.client.chronicles.ChroniclesKeys;
import fr.eriniumgroup.skyzer.web.WebActionRouter;
import fr.eriniumgroup.skyzer.web.WebSetup;
import fr.eriniumgroup.skyzer.web.packet.C2SWebAction;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.LinkedHashMap;
import java.util.Map;

/** Une touche par écran, non assignée au départ : à régler dans Options > Commandes. La même touche referme l'écran. */
public final class ScreenKeys {

    private static final Map<String, KeyMapping> KEYS = new LinkedHashMap<>();

    static {
        for (String tab : new String[]{"crew", "domain", "contracts", "codex", "orders", "etals", "mail", "daily"}) {
            add(tab, "skyzer_beyond.book.tab." + tab);
        }
        add("warps", "skyzer_beyond.essentials.warps.title");
        add("kits", "skyzer_beyond.essentials.kits.title");
        add("trades", "skyzer_beyond.exchange.trades.title");
    }

    private ScreenKeys() {}

    private static void add(String screen, String name) {
        KEYS.put(screen, new KeyMapping(name, InputConstants.Type.KEYSYM, InputConstants.UNKNOWN.getValue(), "key.categories.skyzer_beyond"));
    }

    /** Vrai si cette touche ouvre cet écran. */
    static boolean opens(String screen, int key, int scan) {
        KeyMapping k = screen.equals("book") ? ChroniclesKeys.OPEN_BOOK : KEYS.get(screen);
        return k != null && k.matches(key, scan);
    }

    @Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class Register {
        @SubscribeEvent
        public static void keys(RegisterKeyMappingsEvent e) {
            KEYS.values().forEach(e::register);
        }
    }

    @Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID, value = Dist.CLIENT)
    public static final class Tick {
        @SubscribeEvent
        public static void tick(TickEvent.ClientTickEvent e) {
            if (e.phase != TickEvent.Phase.END) {
                return;
            }
            KEYS.forEach((screen, key) -> {
                while (key.consumeClick()) {
                    Minecraft mc = Minecraft.getInstance();
                    if (mc.screen == null && mc.getConnection() != null) {
                        WebSetup.PACKETS.sendToServer(new C2SWebAction(screen, WebActionRouter.KIT_OPEN, "{}"));
                    }
                }
            });
        }
    }
}
