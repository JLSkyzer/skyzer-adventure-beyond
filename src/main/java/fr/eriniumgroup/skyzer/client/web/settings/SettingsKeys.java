package fr.eriniumgroup.skyzer.client.web.settings;

import com.mojang.blaze3d.platform.InputConstants;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Touche « Réglages de Skyzer » : non assignée par défaut (aucun conflit), à régler dans Options > Commandes. */
public final class SettingsKeys {

    public static final KeyMapping OPEN = new KeyMapping("key.skyzer_beyond.settings", InputConstants.Type.KEYSYM,
            InputConstants.UNKNOWN.getValue(), "key.categories.skyzer_beyond");

    private SettingsKeys() {}

    @Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class Register {
        @SubscribeEvent
        public static void keys(RegisterKeyMappingsEvent e) {
            e.register(OPEN);
        }
    }

    @Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID, value = Dist.CLIENT)
    public static final class Tick {
        @SubscribeEvent
        public static void tick(TickEvent.ClientTickEvent e) {
            if (e.phase == TickEvent.Phase.END && OPEN.consumeClick()) {
                Minecraft mc = Minecraft.getInstance();
                if (!(mc.screen instanceof SettingsScreen)) {
                    mc.setScreen(new SettingsScreen(mc.screen));
                }
            }
        }
    }
}
