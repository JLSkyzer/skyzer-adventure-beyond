package fr.eriniumgroup.skyzer.spawn.welcome;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.core.config.DataDir;
import fr.eriniumgroup.skyzer.core.persistence.AtomicFiles;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

/** Contenu de l'accueil par langue : {@code config/skyzer_beyond/accueil/accueil.<lang>.json}, jamais écrasé ; JSON invalide → contenu précédent gardé. */
public final class WelcomeContent {

    private static final Pattern LANG = Pattern.compile("[a-z]{2}_[a-z]{2}");
    private static final Map<String, WelcomePage> CACHE = new HashMap<>();

    private WelcomeContent() {}

    private static Path file(String lang) {
        return DataDir.of("accueil").resolve("accueil." + lang + ".json");
    }

    /** Page de la langue (repli {@code en_us}, puis page vide). */
    public static synchronized WelcomePage page(String lang) {
        String l = LANG.matcher(lang).matches() ? lang : "en_us";
        WelcomePage p = load(l);
        if (p == null && !l.equals("en_us")) {
            p = load("en_us");
        }
        return p != null ? p : new WelcomePage("", java.util.List.of(), java.util.List.of());
    }

    private static WelcomePage load(String lang) {
        Path f = file(lang);
        if (!Files.isRegularFile(f)) {
            return CACHE.get(lang);
        }
        try {
            Optional<WelcomePage> parsed = WelcomePage.parse(Files.readString(f, StandardCharsets.UTF_8));
            if (parsed.isPresent()) {
                CACHE.put(lang, parsed.get());
            } else {
                SkyzerBeyond.LOGGER.error("[skyzer_beyond] accueil invalide ignoré, fichier conservé : {}", f);
            }
        } catch (IOException e) {
            SkyzerBeyond.LOGGER.error("[skyzer_beyond] accueil illisible : {}", f, e);
        }
        return CACHE.get(lang);
    }

    /** Écriture atomique puis relecture ; faux si la page est invalide. */
    public static synchronized boolean save(String lang, WelcomePage page) {
        if (!LANG.matcher(lang).matches() || WelcomePage.parse(page.toJson()).isEmpty()) {
            return false;
        }
        try {
            AtomicFiles.write(file(lang), page.toJson());
        } catch (IOException e) {
            SkyzerBeyond.LOGGER.error("[skyzer_beyond] écriture de l'accueil impossible", e);
            return false;
        }
        CACHE.remove(lang);
        return load(lang) != null;
    }

    public static synchronized void clearCacheForTests() {
        CACHE.clear();
    }
}
