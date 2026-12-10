package fr.eriniumgroup.skyzer.mail.relay;

import fr.eriniumgroup.skyzer.chronicles.book.BookTabs;
import fr.eriniumgroup.skyzer.core.registry.ModRegistries;
import fr.eriniumgroup.skyzer.essentials.command.EriniumCommandMapping;
import fr.eriniumgroup.skyzer.web.WebActionRouter;
import fr.eriniumgroup.skyzer.web.WebScreens;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.DistExecutor;

/** Branchement du Relais postal (§9.5) : bloc, écran, actions, /mail, onglet du livre. */
public final class PostalSetup {

    private PostalSetup() {}

    /** Écran web (aussi appelé par les tests). */
    public static void declareScreens() {
        WebScreens.declare("mail", "skyzer_beyond.mail.ui.", "skyzer_beyond.book.tab.");
    }

    public static void init(IEventBus modBus) {
        PostalContent.init();
        declareScreens();
        EriniumCommandMapping.addRoots("mail");
        MailWebActions.register();
        WebActionRouter.registerOpen("mail", (p, payload) -> MailScreens.open(p));
        BookTabs.register("mail", "mail", 60);
        MinecraftForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> MailCommands.register(e.getDispatcher()));
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == ModRegistries.MAIN_TAB.getKey()) {
                e.accept(PostalContent.RELAIS_POSTAL_ITEM.get());
            }
        });
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> fr.eriniumgroup.skyzer.client.mail.MailClient.init(modBus));
    }
}
