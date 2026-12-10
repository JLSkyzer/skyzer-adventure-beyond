package fr.eriniumgroup.skyzer.codex;

import fr.eriniumgroup.skyzer.chronicles.book.BookTabs;
import fr.eriniumgroup.skyzer.codex.daily.DailyCommands;
import fr.eriniumgroup.skyzer.codex.daily.DailyConfig;
import fr.eriniumgroup.skyzer.codex.daily.DailyLoginEvents;
import fr.eriniumgroup.skyzer.codex.daily.DailyScreen;
import fr.eriniumgroup.skyzer.codex.loot.CodexLootConfig;
import fr.eriniumgroup.skyzer.codex.reward.CodexFragmentReward;
import fr.eriniumgroup.skyzer.codex.web.CodexScreen;
import fr.eriniumgroup.skyzer.core.registry.ModRegistries;
import fr.eriniumgroup.skyzer.essentials.command.EriniumCommandMapping;
import fr.eriniumgroup.skyzer.economy.reward.RewardTypes;
import fr.eriniumgroup.skyzer.sceau.SceauAuthenticatedEvent;
import fr.eriniumgroup.skyzer.web.WebScreens;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStartingEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.DistExecutor;

/** Branchement du Codex, de la Boussole de résonance et de la récompense de connexion (M9). */
public final class CodexSetup {

    private CodexSetup() {}

    public static void init(IEventBus modBus) {
        CodexContent.init();
        CodexPermissions.init();
        EriniumCommandMapping.addRoots("daily");
        // les types de M2 doivent exister avant que les fichiers soient lus ; idempotent
        RewardTypes.registerBuiltins();
        RewardTypes.register("codex_fragment", CodexFragmentReward.CODEC);
        CodexNetwork.init();
        declareScreens();
        BookTabs.register("codex", CodexScreen.SCREEN, 20);
        BookTabs.register("daily", DailyScreen.SCREEN, 70);
        CodexScreen.register();
        DailyScreen.register();

        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == ModRegistries.MAIN_TAB.getKey()) {
                e.accept(CodexContent.RESONANCE_COMPASS.get());
                e.accept(CodexContent.AUTEL_ITEM.get());
            }
        });
        MinecraftForge.EVENT_BUS.addListener((ServerStartingEvent e) -> {
            CodexCollections.reload();
            CodexLootConfig.reload();
            DailyConfig.reload(e.getServer());
        });
        MinecraftForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> CodexService.forgetPending());
        MinecraftForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> {
            CodexCommands.register(e.getDispatcher());
            DailyCommands.register(e.getDispatcher());
        });
        MinecraftForge.EVENT_BUS.addListener((SceauAuthenticatedEvent e) -> {
            CodexNetwork.catalog(e.getPlayer());
            DailyLoginEvents.joined(e.getPlayer());
        });
        MinecraftForge.EVENT_BUS.addListener(
                (PlayerEvent.PlayerLoggedOutEvent e) -> CodexScreen.forget(e.getEntity().getUUID()));

        DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> fr.eriniumgroup.skyzer.client.codex.CodexClientSetup.init(modBus));
    }

    /** Écrans web (arguments littéraux, lus par un test des sources). */
    public static void declareScreens() {
        WebScreens.declare("codex", "skyzer_beyond.codex.ui.", "skyzer_beyond.book.tab.");
        WebScreens.declare("daily", "skyzer_beyond.daily.ui.", "skyzer_beyond.book.tab.");
    }
}
