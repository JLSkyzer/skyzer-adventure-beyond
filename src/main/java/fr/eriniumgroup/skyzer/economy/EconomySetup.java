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
        EconomyContent.init();
        fr.eriniumgroup.skyzer.essentials.command.EriniumCommandMapping.addRoots("balance", "pay", "baltop", "eco");
        fr.eriniumgroup.skyzer.economy.reward.RewardTypes.registerBuiltins();
        declareScreens();
        fr.eriniumgroup.skyzer.web.WebNet.setPurse(p -> EconomyConfig.ENABLED.get() ? Money.format(EconomyService.get(p.server).balance(p.getUUID()), Money.locale(p)) : "");
        fr.eriniumgroup.skyzer.economy.borne.BorneActions.register();
        modBus.addListener((net.minecraftforge.event.BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == fr.eriniumgroup.skyzer.core.registry.ModRegistries.MAIN_TAB.getKey()) {
                EconomyContent.CURRENCY.values().forEach(o -> e.accept(o.get()));
                e.accept(EconomyContent.BORNE_ITEM.get());
            }
        });
    }

    /** Écrans web de l'économie (aussi appelé par les tests, sans bus d'événements). */
    public static void declareScreens() {
        fr.eriniumgroup.skyzer.web.WebScreens.declare("borne", "skyzer_beyond.economy.borne.");
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof net.minecraft.server.level.ServerPlayer p && EconomyConfig.ENABLED.get()) {
            EconomyService.get(p.server).touch(p);
        }
    }
}
