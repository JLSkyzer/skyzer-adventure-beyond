package fr.eriniumgroup.skyzer.client.web.mcef;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Mesure §17 : temps entre l'ouverture d'un écran web et sa première image visible. */
public final class OpenTimings {

    private static final Logger LOG = LogManager.getLogger("skyzer-web");
    private static final Map<String, Long> STARTS = new ConcurrentHashMap<>();

    private OpenTimings() {}

    public static void begin(String screen) {
        STARTS.put(screen, System.nanoTime());
    }

    public static void visible(String screen) {
        Long start = STARTS.remove(screen);
        if (start != null) {
            LOG.info("[skyzer_beyond] screen {} visible in {} ms", screen, (System.nanoTime() - start) / 1_000_000L);
        }
    }
}
