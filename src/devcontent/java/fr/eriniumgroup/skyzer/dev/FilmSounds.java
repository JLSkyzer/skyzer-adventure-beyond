package fr.eriniumgroup.skyzer.dev;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.client.event.sound.PlayStreamingSourceEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Journal client des musiques de la taverne : la demande de lecture, puis l'ouverture réelle du flux par le moteur
 * sonore (elle n'a lieu que si le fichier est trouvé et le volume non nul).
 */
@Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID, value = Dist.CLIENT)
public final class FilmSounds {

    private static final Logger LOG = LogManager.getLogger("skyzer-film");

    static volatile String demandee = "";
    static volatile String flux = "";

    private FilmSounds() {}

    @SubscribeEvent
    public static void onPlay(PlaySoundEvent e) {
        if (System.getProperty("skyzer.film") != null && e.getName().contains("music.taverne")) {
            demandee = e.getName();
            LOG.info("[film] son demandé : {}", e.getName());
        }
    }

    @SubscribeEvent
    public static void onStream(PlayStreamingSourceEvent e) {
        if (System.getProperty("skyzer.film") != null && e.getName().contains("music.taverne")) {
            flux = e.getName();
            LOG.info("[film] flux audio démarré : {} ({})", e.getName(), e.getSound().getSound().getLocation());
        }
    }
}
