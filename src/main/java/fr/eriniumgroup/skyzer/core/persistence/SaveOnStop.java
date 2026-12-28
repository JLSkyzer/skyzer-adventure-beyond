package fr.eriniumgroup.skyzer.core.persistence;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.core.journal.AsyncJournal;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Sauvegarde cohérente : les données du mod sont écrites quand le jeu sauvegarde l'Overworld (même instant que les
 * joueurs et les chunks) ; à l'arrêt, elles sont marquées sales pour la sauvegarde finale et les journaux sont vidés
 * puis fermés (écart E1).
 */
@Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID)
public final class SaveOnStop {

    private SaveOnStop() {}

    @SubscribeEvent
    public static void onLevelSave(LevelEvent.Save e) {
        if (e.getLevel() instanceof ServerLevel l && l.dimension() == Level.OVERWORLD) {
            SkyzerData.saveAll(l.getServer());
        }
    }

    @SubscribeEvent
    public static void onStopping(ServerStoppingEvent e) {
        SkyzerData.markAllDirty();
        AsyncJournal.flushAll();
    }

    @SubscribeEvent
    public static void onStopped(ServerStoppedEvent e) {
        // Sécurité : si la sauvegarde finale n'a pas posé LevelEvent.Save, on écrit ici (plus aucun tick).
        SkyzerData.saveAll(e.getServer());
        SkyzerData.flush();
        // une écriture ratée est retentée une fois, sur place
        SkyzerData.saveAll(e.getServer());
        SkyzerData.flush();
        AsyncJournal.closeAll();
        SkyzerData.clear();
    }
}
