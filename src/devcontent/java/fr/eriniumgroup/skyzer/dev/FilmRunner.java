package fr.eriniumgroup.skyzer.dev;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.client.tutorial.TutorialSteps;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Automate de film (développement seulement, actif avec {@code -Dskyzer.film=<jalon>}) : se connecte tout seul au
 * serveur dédié, joue les étapes du scénario avec de vraies actions de joueur, capture chaque image, écrit un bilan
 * {@code termine.json} et ferme le jeu. L'agent juge sur ces traces, jamais sur le code de sortie.
 */
@Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID, value = Dist.CLIENT)
public final class FilmRunner {

    private static final Logger LOG = LogManager.getLogger("skyzer-film");
    private static final String ID = System.getProperty("skyzer.film");
    private static final long LIMITE_ETAPE_MS = 90_000;

    private enum Phase { TITRE, CONNEXION, ATTENTE_MONDE, SCENE, FIN }

    private static Phase phase = Phase.TITRE;
    private static FilmCapture capture;
    private static List<FilmStep> steps;
    private static boolean login;
    private static boolean toasts;
    private static boolean parked;
    private static int index = -1;
    private static boolean actionJouee;
    private static long debutEtape;
    private static long prêtDepuis;
    private static int imagesDansLeMonde;
    private static String echec;
    private static boolean fermeture;
    private static String legende = "Démarrage du client";
    private static String valeurs = "";
    private static boolean dansEtape;
    private static long debutFin;
    private static boolean coupe;

    private FilmRunner() {}

    /** Suspend la capture (le temps qu'un terrain se charge) : le film passe directement au plan prêt. */
    static void couper(boolean on) {
        coupe = on;
    }

    @SubscribeEvent
    public static void onRender(TickEvent.RenderTickEvent e) {
        if (ID == null) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (e.phase == TickEvent.Phase.START) {
            if (parked && mc.screen != null) {
                var mouse = net.minecraft.client.MouseHandler.class;
                net.minecraftforge.fml.util.ObfuscationReflectionHelper.setPrivateValue(mouse, mc.mouseHandler, 1.0, "f_91507_");
                net.minecraftforge.fml.util.ObfuscationReflectionHelper.setPrivateValue(mouse, mc.mouseHandler, mc.getWindow().getScreenHeight() * 0.6, "f_91508_");
            }
            if (!dansEtape) {
                dansEtape = true;
                try {
                    avancer(mc);
                } catch (RuntimeException ex) {
                    echec("exception : " + ex);
                    LOG.error("[film] exception dans l'automate", ex);
                } finally {
                    dansEtape = false;
                }
            }
        } else if (capture != null && phase != Phase.TITRE && !fermeture && (!coupe || phase == Phase.FIN)) {
            capture.capturer(mc, legende, valeurs);
        }
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent e) {
        if (ID == null || e.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof PauseScreen) {
            mc.setScreen(null);
        }
        if (!toasts) {
            mc.getToasts().clear();
        }
    }

    /** Piles de tous les fils dans le journal : de quoi savoir sur quoi le client est bloqué. */
    private static void pilesDesFils() {
        var texte = new StringBuilder("[film] piles des fils");
        Thread.getAllStackTraces().forEach((fil, pile) -> {
            texte.append("\n\"").append(fil.getName()).append("\" ").append(fil.getState());
            for (StackTraceElement e : pile) {
                texte.append("\n    at ").append(e);
            }
        });
        org.apache.logging.log4j.LogManager.getLogger("skyzer-film").warn(texte.toString());
    }

    private static void echec(String raison) {
        if (echec == null) {
            echec = raison;
            LOG.error("[film] ÉCHEC : {}", raison);
        }
        phase = Phase.FIN;
    }

    private static void avancer(Minecraft mc) {
        switch (phase) {
            case TITRE -> {
                if (mc.getOverlay() == null && mc.level == null
                        && (mc.screen instanceof TitleScreen || mc.screen instanceof fr.eriniumgroup.skyzer.client.screens.title.SkyzerTitleScreen)) {
                    mc.options.pauseOnLostFocus = false;
                    mc.options.tutorialStep = TutorialSteps.NONE;
                    mc.options.onboardAccessibility = false;
                    mc.options.hideBundleTutorial = true;
                    try {
                        capture = new FilmCapture(Path.of("film-" + ID, "frames"), "Skyzer Beyond — " + ID);
                    } catch (IOException ex) {
                        echec("dossier d'images : " + ex);
                        return;
                    }
                    steps = FilmScenarios.byId(ID).steps();
                    login = FilmScenarios.byId(ID).login();
                    toasts = FilmScenarios.byId(ID).toasts();
                    parked = FilmScenarios.byId(ID).parkedMouse();
                    if (FilmScenarios.byId(ID).titre()) {
                        phase = Phase.SCENE;
                        return;
                    }
                    legende = "Connexion au serveur dédié 127.0.0.1";
                    String adresse = "127.0.0.1:" + System.getProperty("skyzer.film.port", "25565");
                    LOG.info("[film] connexion à {}", adresse);
                    ConnectScreen.startConnecting(mc.screen, mc, ServerAddress.parseString(adresse),
                            new ServerData("film", adresse, false), false);
                    phase = Phase.CONNEXION;
                }
            }
            case CONNEXION -> {
                if (login) {
                    phase = Phase.SCENE;
                } else if (mc.screen instanceof DisconnectedScreen) {
                    echec("connexion refusée : " + mc.screen.getTitle().getString());
                } else if (mc.level != null && mc.player != null) {
                    phase = Phase.ATTENTE_MONDE;
                    imagesDansLeMonde = 0;
                }
            }
            case ATTENTE_MONDE -> {
                if (mc.screen instanceof DisconnectedScreen) {
                    echec("déconnecté pendant le chargement");
                    return;
                }
                imagesDansLeMonde++;
                if (imagesDansLeMonde > 120 && mc.screen == null) {
                    legende = "Joueur connecté : " + mc.player.getGameProfile().getName();
                    phase = Phase.SCENE;
                }
            }
            case SCENE -> jouer(mc);
            case FIN -> terminer(mc);
        }
    }

    private static void jouer(Minecraft mc) {
        if (!login && (mc.level == null || mc.player == null)) {
            echec("connexion perdue pendant l'étape " + index);
            return;
        }
        if (index >= 0 && index < steps.size() && !steps.get(index).mortVoulue() && mc.screen instanceof DeathScreen) {
            echec("le joueur est mort pendant l'étape " + (index + 1) + " : " + steps.get(index).legend());
            return;
        }
        long now = System.currentTimeMillis();
        if (index < 0 || (actionJouee && prêtDepuis != 0 && now - prêtDepuis >= steps.get(index).holdMs())) {
            index++;
            actionJouee = false;
            prêtDepuis = 0;
            if (index >= steps.size()) {
                phase = Phase.FIN;
                return;
            }
            debutEtape = now;
            FilmStep s = steps.get(index);
            legende = s.legend();
            LOG.info("[film] étape {}/{} : {}", index + 1, steps.size(), s.legend());
            s.action().accept(mc);
            actionJouee = true;
        }
        FilmStep s = steps.get(index);
        valeurs = s.values().apply(mc);
        if (prêtDepuis == 0) {
            if (s.ready().test(mc)) {
                prêtDepuis = now;
            } else if (now - debutEtape > LIMITE_ETAPE_MS) {
                pilesDesFils();
                echec("étape non prête au bout de 90 s : " + s.legend() + " (écran : " + FilmActions.screenName(mc) + ")");
            }
        }
    }

    private static void terminer(Minecraft mc) {
        if (debutFin == 0) {
            debutFin = System.currentTimeMillis();
            legende = echec == null ? "Film terminé" : "ÉCHEC : " + echec;
        }
        if (System.currentTimeMillis() - debutFin < 2500 || fermeture) {
            return;
        }
        fermeture = true;
        int images = 0;
        if (capture != null) {
            images = capture.images();
            capture.fermer();
        }
        String json = "{\"film\":\"" + ID + "\",\"images\":" + images + ",\"echec\":"
                + (echec == null ? "null" : "\"" + echec.replace("\\", "\\\\").replace("\"", "'") + "\"") + "}\n";
        try {
            Files.writeString(Path.of("film-" + ID, "termine.json"), json, StandardCharsets.UTF_8);
        } catch (IOException ex) {
            LOG.error("[film] termine.json non écrit", ex);
        }
        LOG.info("[film] bilan : {}", json.strip());
        // des mods du pack laissent des fils ouverts après un échec : sans cela, le processus garderait le verrou des essais
        Thread end = new Thread(() -> {
            try {
                Thread.sleep(90_000);
            } catch (InterruptedException ex) {
                return;
            }
            Runtime.getRuntime().halt(1);
        }, "skyzer-film-end");
        end.setDaemon(true);
        end.start();
        mc.stop();
    }
}
