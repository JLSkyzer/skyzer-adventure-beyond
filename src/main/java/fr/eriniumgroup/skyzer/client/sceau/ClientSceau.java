package fr.eriniumgroup.skyzer.client.sceau;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.sceau.net.SceauNet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Côté client du changement de mot de passe : état « Sceau actif », écran de changement, bouton du menu Échap. */
@Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID, value = Dist.CLIENT)
public final class ClientSceau {

    private static volatile boolean active;

    private ClientSceau() {}

    public static boolean active() {
        return active;
    }

    public static void init() {
        SceauNet.onStatus = m -> active = m.active();
        SceauNet.onChallenge = ch -> Minecraft.getInstance().execute(() -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.screen instanceof SceauScreen s) {
                s.updateChange(ch);
            } else if (mc.player != null) {
                mc.setScreen(SceauScreen.forChange(ch, mc.player.getGameProfile().getName()));
            }
        });
        SceauNet.onResult = r -> Minecraft.getInstance().execute(() -> {
            Minecraft mc = Minecraft.getInstance();
            if (r.ok()) {
                mc.setScreen(null);
                if (mc.player != null) {
                    mc.player.displayClientMessage(Component.translatable("skyzer_beyond.sceau.page.changed"), false);
                }
            }
        });
    }

    @SubscribeEvent
    public static void onPauseInit(ScreenEvent.Init.Post e) {
        if (active && e.getScreen() instanceof PauseScreen) {
            e.addListener(Button.builder(Component.translatable("skyzer_beyond.sceau.pause.button"),
                            b -> Minecraft.getInstance().player.connection.sendCommand("sceau password"))
                    .bounds(4, e.getScreen().height - 24, 98, 20).build());
        }
    }
}
