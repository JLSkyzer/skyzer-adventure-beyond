package fr.eriniumgroup.skyzer;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Gardes d'architecture (§16, §14 bis), lues dans les .class compilés sans les charger :
 * <ul>
 *   <li>aucune classe {@code net.minecraft.client} hors des paquets client : le jar démarre sur un serveur dédié ;</li>
 *   <li>aucune classe de MCEF hors de {@code client/web/mcef} ;</li>
 *   <li>aucune classe d'un mod optionnel hors de {@code compat/<mod>}.</li>
 * </ul>
 */
class IsolationTest {

    private static final String RACINE = "fr/eriniumgroup/skyzer/";

    @Test
    void lesClassesClientRestentDansLesPaquetsClient() throws IOException {
        assertAucune("net/minecraft/client/", RACINE + "client/", RACINE + "mixin/client/");
    }

    /** Sans elle, un point d'accroche nommé en clair marche en développement et meurt sans bruit dans le jar livré. */
    @Test
    void chaqueConfigurationDeMixinsDeclareLaRefmap() throws IOException {
        try (Stream<Path> l = Files.list(Path.of("src/main/resources"))) {
            for (Path f : l.filter(p -> p.toString().endsWith(".mixins.json")).toList()) {
                assertTrue(Files.readString(f, StandardCharsets.UTF_8).contains("\"refmap\": \"skyzer_beyond.refmap.json\""), f + " sans refmap");
            }
        }
    }

    @Test
    void mcefNestNommeQueDansClientWebMcef() throws IOException {
        assertAucune("com/cinemamod/", RACINE + "client/web/mcef/");
        assertAucune("org/cef/", RACINE + "client/web/mcef/");
    }

    @Test
    void clientWebMcefNestNommeQueDepuisClient() throws IOException {
        assertAucune(RACINE + "client/web/mcef/", RACINE + "client/");
    }

    @Test
    void lesModsOptionnelsNeSontNommesQueDansCompat() throws IOException {
        assertAucune("appeng/", RACINE + "compat/ae2/", RACINE + "client/compat/ae2/");
        assertAucune("dev/ftb/mods/ftbteams/", RACINE + "compat/ftbteams/");
        assertAucune("dev/ftb/mods/ftbchunks/", RACINE + "compat/ftbchunks/");
        // un pont de mixin.bridge cite sa cible dans un texte : il ne charge rien si le mod est absent
        assertAucune("li/cil/oc2/", RACINE + "compat/oc2r/", RACINE + "mixin/bridge/");
        assertAucune("dev/architectury/", RACINE + "compat/architectury/", RACINE + "compat/ftbchunks/", RACINE + "compat/ftbteams/");
        assertAucune("mezz/jei/", RACINE + "client/compat/jei/");
        for (String xaero : new String[]{"xaero/map/", "xaero/common/", "xaero/hud/"}) {
            assertAucune(xaero, RACINE + "client/compat/xaero/", RACINE + "mixin/bridge/");
        }
    }

    /** Échoue si une classe hors des préfixes autorisés contient {@code motif} dans son pool de constantes. */
    private static void assertAucune(String motif, String... autorises) throws IOException {
        List<String> fautifs = new ArrayList<>();
        byte[] cherche = motif.getBytes(StandardCharsets.UTF_8);
        for (Path dossier : dossiersDeClasses()) {
            try (Stream<Path> fichiers = Files.walk(dossier)) {
                for (Path f : (Iterable<Path>) fichiers.filter(x -> x.toString().endsWith(".class"))::iterator) {
                    String nom = dossier.relativize(f).toString().replace(java.io.File.separatorChar, '/');
                    boolean autorise = false;
                    for (String a : autorises) {
                        autorise |= nom.startsWith(a);
                    }
                    if (!autorise && contient(Files.readAllBytes(f), cherche)) {
                        fautifs.add(nom);
                    }
                }
            }
        }
        assertTrue(fautifs.isEmpty(), motif + " nommé hors des paquets autorisés : " + fautifs);
    }

    private static List<Path> dossiersDeClasses() {
        String chemins = System.getProperty("skyzer.mainClasses", "");
        List<Path> dossiers = new ArrayList<>();
        for (String c : chemins.split(java.io.File.pathSeparator)) {
            if (!c.isBlank() && Files.isDirectory(Path.of(c))) {
                dossiers.add(Path.of(c));
            }
        }
        assertTrue(!dossiers.isEmpty(), "skyzer.mainClasses vide : lancer par ./gradlew test");
        return dossiers;
    }

    private static boolean contient(byte[] octets, byte[] motif) {
        outer:
        for (int i = 0; i <= octets.length - motif.length; i++) {
            for (int j = 0; j < motif.length; j++) {
                if (octets[i + j] != motif[j]) {
                    continue outer;
                }
            }
            return true;
        }
        return false;
    }
}
