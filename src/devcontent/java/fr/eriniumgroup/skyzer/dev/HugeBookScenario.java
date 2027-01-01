package fr.eriniumgroup.skyzer.dev;

import fr.eriniumgroup.skyzer.chronicles.ChronicleRepository;
import fr.eriniumgroup.skyzer.chronicles.ChroniclesService;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerPlayer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static fr.eriniumgroup.skyzer.dev.FilmActions.*;
import static fr.eriniumgroup.skyzer.dev.FilmKit.*;

/** Le livre et l'éditeur avec 10 000 quêtes dans 100 chapitres, lus dans de vrais fichiers ({@code essai_*}). */
final class HugeBookScenario implements FilmScenario {

    private static final Logger LOG = LogManager.getLogger("skyzer-film");

    private int number;

    @Override
    public String id() {
        return "livre-immense";
    }

    @Override
    public boolean titre() {
        return true;
    }

    @Override
    public boolean login() {
        return true;
    }

    private void photo(List<FilmStep> s, String name) {
        MenusScenario.photo(s, "film-" + id(), ++number, name);
    }

    private static void server(Minecraft mc, Consumer<ServerPlayer> r) {
        var srv = mc.getSingleplayerServer();
        srv.execute(() -> r.accept(srv.getPlayerList().getPlayers().get(0)));
    }

    private static int rows(Minecraft mc, String key) {
        var state = pageState(mc);
        return state.isJsonObject() && state.getAsJsonObject().get(key) instanceof com.google.gson.JsonObject o ? o.size() : 0;
    }

    private void step(List<FilmStep> s, String name, int hold, String... gestures) {
        faire(s, name, mc -> act(mc, gestures), hold);
        photo(s, name.toLowerCase().replaceAll("[^a-zà-ÿ0-9]+", "-"));
    }

    @Override
    public List<FilmStep> steps() {
        List<FilmStep> s = new ArrayList<>();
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
        faire(s, "Début de partie", mc -> server(mc, p -> {
            var defs = ChronicleRepository.get().definitions();
            LOG.info("[film] {} quêtes, {} chapitres, {} groupes", defs.quests().size(), defs.chapters().size(), defs.groups().size());
            for (int i = 0; i < 145; i++) {
                ChroniclesService.get(p.server).forceComplete(p.getUUID(), "essai_%02d_%02d".formatted(i / 100, i % 100));
            }
        }), 4000);
        long[] at = {0};
        souple(s, "Le livre : 10 000 quêtes, 100 chapitres", mc -> {
            at[0] = System.nanoTime();
            cmd(mc, "skz chronicles book");
        }, mc -> painted(mc) && rows(mc, "index") > 0, 20_000, 3000);
        faire(s, "Mesure", mc -> LOG.info("[film] sommaire : {} quêtes reçues, {} ms après l'ouverture", rows(mc, "index"), (System.nanoTime() - at[0]) / 1_000_000), 100);
        photo(s, "ouverture");
        step(s, "Un clic replie le groupe", 2500, ".ents button.grp::Réseau, partie 1");
        step(s, "Un autre clic en ouvre un autre", 2500, ".ents button.grp::Sève, partie 2");
        step(s, "Un autre groupe, un autre chapitre", 1200, ".ents button.grp::Sève, partie 2", ".ents button.grp::Racine, partie 10");
        step(s, "Chapitre 95", 3500, ".ents button::Comptoir 95");
        step(s, "Chercher parmi les 10 000 quêtes", 3000, ".inp>>orbite de givre");
        step(s, "Plusieurs mots, accents ou non", 3000, ".inp>>seve de foret", ".inp>>seve de givre comptoir 95");
        step(s, "Un clic mène à la quête", 4000, ".row");
        step(s, "Ce qu'on peut faire maintenant", 3000, ".chip::" + said("chronicles.ui.todo"));
        step(s, "Retour à la carte", 1500, ".chip::" + said("chronicles.ui.todo"));
        faire(s, "Livre refermé", mc -> mc.player.closeContainer(), 800);
        souple(s, "L'éditeur, avec le même livre", mc -> cmd(mc, "skz chronicles editor"), mc -> painted(mc) && rows(mc, "all") > 0, 20_000, 3500);
        faire(s, "Mesure", mc -> LOG.info("[film] éditeur : {} quêtes reçues", rows(mc, "all")), 100);
        photo(s, "editeur");
        faire(s, "Éditeur refermé", mc -> mc.setScreen(null), 800);
        return s;
    }
}
