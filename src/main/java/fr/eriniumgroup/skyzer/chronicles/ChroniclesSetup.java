package fr.eriniumgroup.skyzer.chronicles;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.chronicles.book.BookActions;
import fr.eriniumgroup.skyzer.chronicles.book.BookTabs;
import fr.eriniumgroup.skyzer.chronicles.book.StarterBook;
import fr.eriniumgroup.skyzer.chronicles.command.ChroniclesCommands;
import fr.eriniumgroup.skyzer.chronicles.editor.EditorActions;
import fr.eriniumgroup.skyzer.chronicles.network.ChroniclesNetwork;
import fr.eriniumgroup.skyzer.chronicles.reward.ChoiceReward;
import fr.eriniumgroup.skyzer.chronicles.reward.RewardTableReward;
import fr.eriniumgroup.skyzer.chronicles.team.TeamResolvers;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.core.progress.ActProvider;
import fr.eriniumgroup.skyzer.core.registry.ModRegistries;
import fr.eriniumgroup.skyzer.economy.reward.RewardTypes;
import fr.eriniumgroup.skyzer.sceau.SceauAuthenticatedEvent;
import fr.eriniumgroup.skyzer.web.WebScreens;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.HoverEvent;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.server.ServerStartingEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.ModList;

/** Branchement des Chroniques (M7). */
public final class ChroniclesSetup {

    private ChroniclesSetup() {}

    public static void init(IEventBus modBus) {
        ChroniclesContent.init();
        ChroniclesPermissions.init();
        RewardTypes.register(RewardTableReward.TYPE, RewardTableReward.CODEC);
        RewardTypes.register(ChoiceReward.TYPE, ChoiceReward.CODEC);
        ChroniclesNetwork.init();
        declareScreens();
        BookTabs.register("chronicles", BookActions.SCREEN, 0);
        BookActions.register();
        EditorActions.register();
        ActProvider.setSource((server, player) -> ChroniclesService.get(server).currentAct(player));
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == ModRegistries.MAIN_TAB.getKey()) {
                e.accept(ChroniclesContent.CHRONICLES_BOOK.get());
            }
        });
        MinecraftForge.EVENT_BUS.addListener((ServerStartingEvent e) -> ChronicleRepository.get().reload());
        MinecraftForge.EVENT_BUS.addListener((ServerStartedEvent e) -> {
            started();
            // reprend les compteurs d'avant les clés d'objectif tant que les fichiers n'ont pas bougé
            ChroniclesService.get(e.getServer()).reevaluate();
        });
        MinecraftForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> {
            ChroniclesService.clear();
            EditorActions.forgetUndo();
        });
        MinecraftForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> ChroniclesCommands.register(e.getDispatcher()));
        MinecraftForge.EVENT_BUS.addListener((SceauAuthenticatedEvent e) -> entered(e.getPlayer()));
        MinecraftForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent e) -> netherSeenBefore(e.getEntity()));
        MinecraftForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> {
            BookActions.forget(e.getEntity().getUUID());
            EditorActions.forget(e.getEntity().getUUID());
        });
        MinecraftForge.EVENT_BUS.addListener((TickEvent.ServerTickEvent e) -> {
            if (e.phase == TickEvent.Phase.END) {
                BookActions.tick(e.getServer());
                EditorActions.tick(e.getServer());
            }
        });
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> fr.eriniumgroup.skyzer.client.chronicles.ChroniclesKeys.init(modBus));
    }

    /** Vraie entrée en jeu : le livre du départ, ce qui attend au courrier ou dans le livre, et la quête suivie. */
    private static void entered(net.minecraft.server.level.ServerPlayer p) {
        StarterBook.grantIfFirst(p);
        if (!ChroniclesConfig.enabled()) {
            return;
        }
        ChroniclesService service = ChroniclesService.get(p.server);
        service.mailOwed(p);
        int waiting = service.unclaimedCount(p.getUUID());
        if (waiting > 0) {
            p.sendSystemMessage(Texts.tr("chronicles.login.unclaimed", waiting).withStyle(s -> s
                    .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/skz chronicles book"))
                    .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Texts.tr("chronicles.login.open")))));
        }
        ChroniclesNetwork.follow(p);
    }

    /** Un joueur déjà passé par le Nether avant l'existence de cette règle garde son Acte 2. */
    private static void netherSeenBefore(net.minecraft.world.entity.player.Player player) {
        if (ChroniclesConfig.enabled() && player instanceof net.minecraft.server.level.ServerPlayer p) {
            var seen = p.server.getAdvancements().getAdvancement(new net.minecraft.resources.ResourceLocation("story/enter_the_nether"));
            if (seen != null && p.getAdvancements().getOrStartProgress(seen).isDone()) {
                ChroniclesService.get(p.server).reachAct(p,
                        ChroniclesConfig.actOf(net.minecraft.world.level.Level.NETHER.location()));
            }
        }
    }

    /** Écrans web des Chroniques (arguments littéraux, lus par un test des sources). */
    public static void declareScreens() {
        WebScreens.declare("book", "skyzer_beyond.book.", "skyzer_beyond.chronicles.ui.");
        WebScreens.declare("chronicles_editor", "skyzer_beyond.book.", "skyzer_beyond.chronicles.ui.",
                "skyzer_beyond.chronicles.editor.");
    }

    private static void started() {
        TeamResolvers.select();
        if (!fr.eriniumgroup.skyzer.crew.CrewConfig.enabled() && ModList.get().isLoaded("ftbteams")) {
            try {
                fr.eriniumgroup.skyzer.compat.ftbteams.FtbTeamEvents.register();
            } catch (RuntimeException | LinkageError e) {
                SkyzerBeyond.LOGGER.error("[Chronicles] FTB Teams events unavailable", e);
            }
        }
        BookTabs.verify();
    }
}
