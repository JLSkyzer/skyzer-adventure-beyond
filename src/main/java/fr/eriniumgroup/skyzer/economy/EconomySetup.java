package fr.eriniumgroup.skyzer.economy;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.core.permission.SkyzerPermissions;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Branchement de l'économie. */
@Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID)
public final class EconomySetup {

    private EconomySetup() {}

    public static void init(IEventBus modBus) {
        SkyzerPermissions.init();
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof net.minecraft.server.level.ServerPlayer p && EconomyConfig.ENABLED.get()) {
            EconomyService.get(p.server).touch(p);
        }
    }
}
