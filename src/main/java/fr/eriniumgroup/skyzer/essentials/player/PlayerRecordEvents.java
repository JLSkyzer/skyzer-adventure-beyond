package fr.eriniumgroup.skyzer.essentials.player;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID)
public final class PlayerRecordEvents {

    private PlayerRecordEvents() {}

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            PlayerRecords.get(p.server).touch(p);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            PlayerRecords.get(p.server).logout(p);
        }
    }
}
