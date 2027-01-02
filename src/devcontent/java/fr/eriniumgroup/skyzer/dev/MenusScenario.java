package fr.eriniumgroup.skyzer.dev;

import fr.eriniumgroup.skyzer.spawn.SpawnState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.ChatOptionsScreen;
import net.minecraft.client.gui.screens.AccessibilityOptionsScreen;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.CreditsAndAttributionScreen;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.LanguageSelectScreen;
import net.minecraft.client.gui.screens.MouseSettingsScreen;
import net.minecraft.client.gui.screens.OnlineOptionsScreen;
import net.minecraft.client.gui.screens.OptionsScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.ShareToLanScreen;
import net.minecraft.client.gui.screens.SkinCustomizationScreen;
import net.minecraft.client.gui.screens.SoundOptionsScreen;
import net.minecraft.client.gui.screens.achievement.StatsScreen;
import net.minecraft.client.gui.screens.controls.ControlsScreen;
import net.minecraft.client.gui.screens.controls.KeyBindsScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.telemetry.TelemetryInfoScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.gui.ModListScreen;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.lwjgl.glfw.GLFW;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import static fr.eriniumgroup.skyzer.dev.FilmActions.act;
import static fr.eriniumgroup.skyzer.dev.FilmActions.clickAt;
import static fr.eriniumgroup.skyzer.dev.FilmActions.cmd;
import static fr.eriniumgroup.skyzer.dev.FilmActions.keyOnScreen;
import static fr.eriniumgroup.skyzer.dev.FilmActions.said;
import static fr.eriniumgroup.skyzer.dev.FilmKit.faire;
import static fr.eriniumgroup.skyzer.dev.FilmKit.lacet;
import static fr.eriniumgroup.skyzer.dev.FilmKit.souple;
import static fr.eriniumgroup.skyzer.dev.FilmKit.tangage;

/**
 * Tous les menus de Minecraft habillés, le menu Échap, la liste des joueurs et le spawn neuf, dans un monde solo créé pour
 * l'essai. Une image nommée par vue dans {@code film-menus/vues/}.
 */
final class MenusScenario implements FilmScenario {

    private static final Logger LOG = LogManager.getLogger("skyzer-film");
    private static final String WORLD = "essai-menus";

    private static volatile BlockPos anchor;

    private int number;

    @Override
    public String id() {
        return "menus";
    }

    @Override
    public boolean titre() {
        return true;
    }

    @Override
    public boolean login() {
        return true;
    }

    @Override
    public List<FilmStep> steps() {
        List<FilmStep> s = new ArrayList<>();
        faire(s, "Écran titre", MenusScenario::lockWindow, 4000);
        photo(s, "titre");
        menu(s, "Options", "options", p -> new OptionsScreen(p, options()));
        bouton(s, "Packs de ressources", "packs", "options.resourcepack");
        menu(s, "Personnalisation du skin", "skin", p -> new SkinCustomizationScreen(p, options()));
        menu(s, "Musique et sons", "sons", p -> new SoundOptionsScreen(p, options()));
        menu(s, "Commandes", "commandes", p -> new ControlsScreen(p, options()));
        menu(s, "Touches", "touches-minecraft", p -> new KeyBindsScreen(p, options()));
        menu(s, "Commandes", "commandes-2", p -> new ControlsScreen(p, options()));
        bouton(s, "Touches, comme un joueur", "touches", "controls.keybinds");
        menu(s, "Souris", "souris", p -> new MouseSettingsScreen(p, options()));
        menu(s, "Langue", "langue", p -> new LanguageSelectScreen(p, options(), Minecraft.getInstance().getLanguageManager()));
        menu(s, "Chat", "chat", p -> new ChatOptionsScreen(p, options()));
        menu(s, "Accessibilité", "accessibilite", p -> new AccessibilityOptionsScreen(p, options()));
        menu(s, "En ligne", "en-ligne", p -> OnlineOptionsScreen.createOnlineOptionsScreen(Minecraft.getInstance(), p, options()));
        menu(s, "Télémétrie", "telemetrie", p -> new TelemetryInfoScreen(p, options()));
        menu(s, "Crédits", "credits", CreditsAndAttributionScreen::new);
        menu(s, "Mods", "mods", ModListScreen::new);
        souple(s, "Nouveau monde", mc -> CreateWorldScreen.openFresh(mc, new OptionsScreen(null, options())),
                mc -> mc.screen instanceof CreateWorldScreen, 60_000, 8000);
        faire(s, "Nouveau monde affiché", mc -> {}, 4000);
        photo(s, "nouveau-monde");
        menu(s, "Serveurs", "serveurs", JoinMultiplayerScreen::new);
        menu(s, "Confirmation", "confirmation", p -> new ConfirmScreen(b -> {}, Component.translatable("selectWorld.deleteQuestion"),
                Component.translatable("selectWorld.deleteWarning", WORLD)));
        menu(s, "Déconnexion", "deconnexion", p -> new DisconnectedScreen(p, Component.translatable("disconnect.lost"),
                Component.translatable("disconnect.timeout")));

        faire(s, "Un monde solo neuf", MenusScenario::create, 2000);
        photo(s, "creation");
        for (int i = 0; i < 6; i++) {
            souple(s, "Création du monde", mc -> {}, mc -> mc.level != null && mc.player != null && anchor(mc) != null,
                    80_000, 500, FilmActions::screenName);
        }
        faire(s, "Entrée dans le monde", mc -> {}, 15_000);
        photo(s, "entree");
        souple(s, "Page d'accueil refermée", mc -> {
            if (mc.screen != null) {
                keyOnScreen(mc, 256);
            }
        }, mc -> mc.screen == null, 10_000, 1000);
        faire(s, "Jour, beau temps, en vol", mc -> {
            cmd(mc, "gamemode spectator");
            cmd(mc, "time set 2500");
            cmd(mc, "weather clear 1000000");
        }, 500);
        vue(s, "place", 9, 3.7, 27, 0, 11, 0);
        faire(s, "Debout sur la place", mc -> cmd(mc, "gamemode creative"), 6000);
        faire(s, "Menu Échap", mc -> mc.pauseGame(false), 6000);
        photo(s, "echap");
        faire(s, "Boutons des autres mods", mc -> mc.screen.children().forEach(c ->
                LOG.info("[film] menu Échap : {} {}", c.getClass().getName(), c instanceof AbstractButton b ? b.getMessage().getString() : "")), 200);
        faire(s, "Clic sur Options", mc -> clickAt(mc, 65, 209), 2500);
        photo(s, "echap-options");
        faire(s, "Terminé ramène au menu", mc -> press(mc.screen, "gui.done"), 3000);
        photo(s, "echap-retour");
        faire(s, "Clic sur Équipage", mc -> clickAt(mc, 910, 125), 4000);
        photo(s, "echap-equipage");
        faire(s, "Livre refermé", mc -> keyOnScreen(mc, 256), 1500);
        faire(s, "Menu Échap", mc -> mc.pauseGame(false), 3000);
        faire(s, "Clic sur Contrats", mc -> clickAt(mc, 910, 330), 4000);
        photo(s, "echap-contrats");
        // d'une page à l'autre, on repasse par le menu
        faire(s, "Échap ramène au menu", mc -> keyOnScreen(mc, 256), 2500);
        faire(s, "Clic sur Étals", mc -> act(mc, ".tile .nm::" + said("book.tab.etals")), 3500);
        photo(s, "livre-etals");
        faire(s, "Échap ramène au menu", mc -> keyOnScreen(mc, 256), 2500);
        faire(s, "Clic sur Achats", mc -> act(mc, ".tile .nm::" + said("book.tab.orders")), 3500);
        photo(s, "livre-achats");
        faire(s, "Échap ramène au menu", mc -> keyOnScreen(mc, 256), 2500);
        faire(s, "Clic sur Domaine", mc -> act(mc, ".tile .nm::" + said("book.tab.domain")), 4000);
        photo(s, "livre-domaine");
        faire(s, "Livre refermé", mc -> keyOnScreen(mc, 256), 1500);
        faire(s, "Menu Échap", mc -> mc.pauseGame(false), 3000);
        faire(s, "Clic sur le wiki", mc -> clickAt(mc, 150, 512), 4000);
        photo(s, "wiki");
        faire(s, "Un sujet", mc -> clickAt(mc, 240, 560), 3000);
        photo(s, "wiki-sujet");
        faire(s, "Un article", mc -> clickAt(mc, 240, 300), 3000);
        photo(s, "wiki-article");
        faire(s, "Recherche", mc -> clickAt(mc, 1190, 34), 1500);
        faire(s, "Mot cherché", mc -> "fusion".chars().forEach(c -> mc.screen.charTyped((char) c, 0)), 2500);
        photo(s, "wiki-recherche");
        faire(s, "Échap ferme la recherche", mc -> keyOnScreen(mc, 256), 1500);
        photo(s, "wiki-recherche-fermee");
        faire(s, "Échap ramène au menu", mc -> keyOnScreen(mc, 256), 3000);
        photo(s, "wiki-retour");
        faire(s, "Retour au jeu", mc -> mc.setScreen(null), 1000);
        faire(s, "Liste des joueurs", mc -> mc.options.keyPlayerList.setDown(true), 3000);
        photo(s, "tab");
        faire(s, "Liste refermée", mc -> mc.options.keyPlayerList.setDown(false), 500);
        menu(s, "Options en jeu", "options-en-jeu", p -> new OptionsScreen(p, options()));
        menu(s, "Touches en jeu", "touches-en-jeu", p -> new KeyBindsScreen(p, options()));
        menu(s, "Statistiques", "statistiques", p -> new StatsScreen(p, Minecraft.getInstance().player.getStats()));
        menu(s, "Ouvrir au réseau local", "reseau-local", ShareToLanScreen::new);
        menu(s, "Mondes", "mondes", SelectWorldScreen::new);
        faire(s, "Menus refermés", mc -> mc.setScreen(null), 500);

        faire(s, "Interface masquée", mc -> {
            mc.options.hideGui = true;
            cmd(mc, "gamemode spectator");
        }, 500);
        vue(s, "plaques-seve", 9, 5, 2, 8, 4.5, 6);
        vue(s, "plaques-engrenage", -9, 5, 2, -8, 4.5, 6);
        vue(s, "plaques-etoiles", 9, 5, -2, 8, 4.5, -6);
        vue(s, "statues-est", 42, 5, 0, 54, 3, 0);
        vue(s, "statues-est-pres", 49, 3, -3, 54, 2, -7);
        vue(s, "statues-ouest", -42, 5, 0, -54, 3, 0);
        vue(s, "porte-sud", 0, 6, 40, 0, 5, 60);
        vue(s, "taverne", -14, 7, -28, -30, 5, -33);
        vue(s, "taverne-dedans", -27, 3, -31, -40, 2, -33);
        vue(s, "hall", 16, 12, -10, 27, 7, -32);
        vue(s, "comptoir", 0, 8, -24, 0, 5, -40);
        vue(s, "relais", -24, 9, 10, -40, 4, 22);
        vue(s, "maisons", 14, 10, -14, 38, 4, -20);
        vue(s, "autel", 20, 6, 20, 28, 3, 28);
        vue(s, "ensemble-sud", 0, 45, 75, 0, 5, 0);
        vue(s, "ensemble-nord", -60, 50, -70, 0, 5, 0);
        faire(s, "Interface remise", mc -> mc.options.hideGui = false, 500);
        faire(s, "Menu Échap", mc -> mc.pauseGame(false), 3500);
        faire(s, "Clic sur Sauvegarder et quitter", mc -> clickAt(mc, 150, 672), 3000);
        souple(s, "De retour à l'accueil", mc -> {}, mc -> mc.level == null && FilmActions.screenIs(mc, "SkyzerTitleScreen"), 80_000, 2500,
                FilmActions::screenName);
        photo(s, "retour-accueil");
        return s;
    }

    private static net.minecraft.client.Options options() {
        return Minecraft.getInstance().options;
    }

    private void menu(List<FilmStep> s, String legend, String file, Function<Screen, Screen> make) {
        faire(s, legend, mc -> mc.setScreen(make.apply(mc.level == null ? new OptionsScreen(null, options()) : null)), 1300);
        photo(s, file);
    }

    /** Presse un bouton de l'écran ouvert, reconnu à sa clé de traduction (les points de suspension compris). */
    private void bouton(List<FilmStep> s, String legend, String file, String key) {
        faire(s, legend, mc -> press(mc.screen, key), 2000);
        photo(s, file);
    }

    private static boolean press(ContainerEventHandler in, String key) {
        for (GuiEventListener l : in.children()) {
            if (l instanceof AbstractButton b && b.getMessage().getContents() instanceof TranslatableContents t && t.getKey().equals(key)) {
                b.onPress();
                return true;
            }
            if (l instanceof ContainerEventHandler c && press(c, key)) {
                return true;
            }
        }
        return false;
    }

    /** Les clics sont donnés pour 1280 × 720 : une fenêtre agrandie pendant l'essai les ferait tomber à côté. */
    static void lockWindow(Minecraft mc) {
        long w = mc.getWindow().getWindow();
        GLFW.glfwRestoreWindow(w);
        GLFW.glfwSetWindowSize(w, 1280, 720);
        GLFW.glfwSetWindowAttrib(w, GLFW.GLFW_RESIZABLE, GLFW.GLFW_FALSE);
        // le PC reste utilisable pendant le film : ni la souris ni le clavier d'un humain n'entrent ici, et le curseur n'est pas pris
        GLFW.glfwSetKeyCallback(w, null);
        GLFW.glfwSetCharModsCallback(w, null);
        GLFW.glfwSetMouseButtonCallback(w, null);
        GLFW.glfwSetScrollCallback(w, null);
        GLFW.glfwSetCursorPosCallback(w, null);
        GLFW.glfwSetWindowFocusCallback(w, null);
        mc.options.pauseOnLostFocus = false;
        mc.setWindowActive(false);
    }

    private void photo(List<FilmStep> s, String name) {
        photo(s, "film-menus", ++number, name);
    }

    /** L'image du dernier rendu, sans bandeau. */
    /** Du titre à un monde solo neuf, accueil refermé. */
    static void arrive(List<FilmStep> s) {
        faire(s, "Écran titre", MenusScenario::lockWindow, 3000);
        faire(s, "Un monde solo neuf", MenusScenario::create, 2000);
        for (int i = 0; i < 6; i++) {
            souple(s, "Création du monde", WarehouseScenario::accepted, mc -> WarehouseScenario.accepted(mc) && mc.level != null && mc.player != null
                    && MenusScenario.anchor(mc) != null, 80_000, 500, FilmActions::screenName);
        }
        faire(s, "Entrée dans le monde", mc -> {}, 12_000);
        souple(s, "Page d'accueil refermée", mc -> {
            if (mc.screen != null) {
                keyOnScreen(mc, 256);
            }
        }, mc -> mc.screen == null, 10_000, 1000);
    }

    static void photo(List<FilmStep> s, String film, int n, String name) {
        s.add(FilmStep.of(name, mc -> {
            File file = new File(String.format("%s/vues/%02d-%s.png", film, n, name));
            file.getParentFile().mkdirs();
            try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
                image.writeToFile(file);
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
        }).hold(0));
    }

    /** L'ancre du spawn posé, lue sur le fil du serveur ; null tant qu'il n'est pas prêt. */
    static BlockPos anchor(Minecraft mc) {
        var server = mc.getSingleplayerServer();
        if (server != null && anchor == null) {
            server.execute(() -> {
                SpawnState state = SpawnState.get(server);
                if (state.phase() == SpawnState.Phase.PLACED) {
                    anchor = state.anchor();
                }
            });
        }
        return anchor;
    }

    static void create(Minecraft mc) {
        LevelSettings settings = new LevelSettings(WORLD, GameType.CREATIVE, false, Difficulty.PEACEFUL, true, new GameRules(),
                WorldDataConfiguration.DEFAULT);
        mc.createWorldOpenFlows().createFreshLevel(WORLD, settings, new WorldOptions(20261226L, true, false),
                WorldPresets::createNormalWorldDimensions);
    }

    /** Vue du spawn : l'œil et la cible sont donnés dans le repère du .schem, centré sur le Pylône. */
    private void vue(List<FilmStep> s, String name, double x, double y, double z, double tx, double ty, double tz) {
        faire(s, name, mc -> {
            BlockPos a = anchor(mc);
            Vec3 eye = new Vec3(x, y, z), d = new Vec3(tx, ty, tz).subtract(eye);
            FilmActions.tpLook(mc, a.getX() + x + .5, a.getY() + y - 1.62, a.getZ() + z + .5, lacet(d.x, d.z), tangage(d.x, d.y, d.z));
        }, name.startsWith("ensemble") || name.startsWith("plaques-seve") ? 12_000 : 5000);
        photo(s, name);
    }
}
