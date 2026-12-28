package fr.eriniumgroup.skyzer.economy.journal;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.core.journal.AsyncJournal;
import fr.eriniumgroup.skyzer.core.persistence.WorldPaths;
import fr.eriniumgroup.skyzer.economy.EconomyConfig;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.event.server.ServerStartingEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.time.Instant;

/** Journal des transactions : ajout seul, fichiers par jour, écriture asynchrone par lots. */
@Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID)
public final class TransactionJournal {

    private static volatile AsyncJournal journal;

    private TransactionJournal() {}

    public static synchronized void open(MinecraftServer server) {
        journal = new AsyncJournal(WorldPaths.of(server, "economy"), "transactions");
        journal.purge(EconomyConfig.JOURNAL_DAYS.get());
        journal.append(TxLine.marker(Instant.now(), "SERVER_START"));
    }

    public static void log(String line) {
        AsyncJournal j = journal;
        if (j != null) {
            j.append(line);
        }
    }

    public static void flush() {
        AsyncJournal j = journal;
        if (j != null) {
            j.flush();
        }
    }

    @SubscribeEvent
    public static void onStarting(ServerStartingEvent e) {
        open(e.getServer());
    }

    @SubscribeEvent
    public static void onStopped(ServerStoppedEvent e) {
        journal = null;
    }
}
