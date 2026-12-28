package fr.eriniumgroup.skyzer.dev;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.RedstoneLampBlock;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static fr.eriniumgroup.skyzer.dev.FilmActions.*;

/**
 * M6, M8 et M11 en jeu : échange avec un second joueur, Étals, annuaire, ordres, Relais postal ; Contrats, Tableau,
 * Plaque, classements, rapport. Les données viennent de {@link FilmServer} ({@code /skzfilm}).
 * Commande : {@code film.ps1 -Jalon lot4 -ArgsGradle '-PsansOptionnels'}.
 */
final class Lot4Scenario implements FilmScenario {

    @Override
    public String id() {
        return "lot4";
    }

    @Override
    public boolean login() {
        return true;
    }

    private static FilmStep etape(String legende, Consumer<Minecraft> action) {
        return FilmStep.of(legende, action).show(FilmActions::screenName);
    }

    /** Étape préparée par le serveur : attend son accusé (échec du film après 90 s). */
    private static void serveur(List<FilmStep> s, String legende, String etape, int holdMs) {
        s.add(etape(legende, mc -> {
            FilmAcks.expect(etape);
            cmd(mc, "skzfilm " + etape);
        }).until(mc -> FilmAcks.received(etape)).hold(holdMs));
    }

    private static void fermer(List<FilmStep> s) {
        s.add(etape("Échap", mc -> keyOnScreen(mc, 256)).until(mc -> mc.screen == null).hold(700));
    }

    private static void geste(List<FilmStep> s, String legende, int holdMs, String... gestes) {
        s.add(etape(legende, mc -> {
            if (mc.screen != null) {
                act(mc, gestes);
            }
        }).hold(holdMs));
    }

    /** Écran ouvert par commande ou par clic, puis laissé le temps de charger sa page et son état. */
    private static void ouvrir(List<FilmStep> s, String legende, Consumer<Minecraft> action, int holdMs) {
        s.add(etape(legende, action).until(mc -> mc.screen != null).hold(holdMs));
    }

    private static void commande(List<FilmStep> s, String legende, String command, int holdMs) {
        ouvrir(s, legende, mc -> cmd(mc, command), holdMs);
    }

    private static void bloc(List<FilmStep> s, String legende, BlockPos pos, int holdMs) {
        ouvrir(s, legende, mc -> useBlock(mc, pos), holdMs);
    }

    private static void aller(List<FilmStep> s, String legende, double x, double z, float yaw, float pitch) {
        s.add(etape(legende, mc -> tpLook(mc, x, -60, z, yaw, pitch)).hold(2500));
    }

    private static void tchat(List<FilmStep> s, String legende, int holdMs) {
        s.add(etape(legende, mc -> mc.setScreen(new ChatScreen(""))).hold(holdMs));
        fermer(s);
    }

    @Override
    public List<FilmStep> steps() {
        List<FilmStep> s = new ArrayList<>();
        s.add(etape("Connexion au monde", mc -> {}).until(mc -> mc.level != null && mc.player != null).hold(6000));
        s.add(etape("Écran d'accueil : Échap", mc -> { if (mc.screen != null) { keyOnScreen(mc, 256); } }).hold(1500));
        aller(s, "Place face au chantier", 3.5, 394.5, 0, 10);
        serveur(s, "Décor et seconds joueurs (Lyra, Orin)", "monde", 500);
        s.add(etape("Un peu d'argent", mc -> cmd(mc, "eco give Dev 1000")).hold(800));
        serveur(s, "Les poches de Dev", "poches", 500);

        echange(s);
        etals(s);
        courrierEtOrdres(s);
        contrats(s);
        return s;
    }

    private static void echange(List<FilmStep> s) {
        serveur(s, "M6 : Lyra demande un échange", "demande", 1000);
        tchat(s, "La demande reçue, avec ses boutons", 3000);
        s.add(etape("/trade accept Lyra", mc -> cmd(mc, "trade accept Lyra"))
                .until(mc -> screenIs(mc, "TradeScreen")).hold(2500));
        serveur(s, "Lyra pose son offre et de l'argent", "offre", 2500);
        s.add(etape("Dev propose ses émeraudes", mc -> quickMove(mc, "minecraft:emerald")).hold(1200));
        geste(s, "Dev ajoute 40 Éclats", 4000, "[data-f=amount]>>40", ".card .line .chip");
        geste(s, "Dev se dit prêt", 1500, ".go");
        serveur(s, "Lyra se dit prête", "valider", 1800);
        geste(s, "Dev confirme", 1500, ".go");
        s.add(etape("Lyra confirme : échange conclu", mc -> {
            FilmAcks.expect("valider");
            cmd(mc, "skzfilm valider");
        }).until(mc -> FilmAcks.received("valider") && mc.screen == null).hold(3000));
    }

    private static void etals(List<FilmStep> s) {
        serveur(s, "Les Étals de Lyra et d'Orin, approvisionnés", "etals", 300);
        aller(s, "L'Étal de Lyra", 3.5, 401.5, 0, 25);
        bloc(s, "Vue d'un acheteur", Lot4Plan.ETAL_LYRA, 4500);
        geste(s, "Acheter un lot de fer", 3500, ".go");
        fermer(s);

        aller(s, "L'emplacement de son propre Étal", 7.5, 401.5, 0, 30);
        serveur(s, "Un Étal en main", "main_etal", 800);
        s.add(etape("Poser son Étal devant un coffre rempli", mc -> {
            mc.player.getInventory().selected = 0;
            placeOnTop(mc, Lot4Plan.ETAL_DEV.below());
        }).until(mc -> blockIs(mc, Lot4Plan.ETAL_DEV, "skyzer_beyond:stall")).hold(1500));
        bloc(s, "Écran de gestion de l'Étal", Lot4Plan.ETAL_DEV, 4000);
        geste(s, "Nommer l'Étal", 2300, "3@.ents button", "[data-f=name]>>Atelier de Dev");
        geste(s, "Choisir un objet du coffre", 1800, "2@.ents button", ".body .grid:last-child .tile");
        geste(s, "Lot de 16", 600, ".step .num>>16");
        geste(s, "Prix du lot", 1200, "[data-f=price]>>3,50");
        geste(s, "Ajouter l'offre", 1500, ".go");
        s.add(etape("L'offre est en vente", mc -> {}).hold(3500));
        fermer(s);
        aller(s, "Les trois Étals", 7.5, 398.5, 0, 12);
        commande(s, "/stalls : l'annuaire", "stalls", 5500);
        fermer(s);
    }

    private static void courrierEtOrdres(List<FilmStep> s) {
        serveur(s, "Des ordres d'achat de Lyra et d'Orin", "ordres", 300);
        commande(s, "/orders : les ordres d'achat", "orders", 4500);
        geste(s, "Livrer sur un ordre", 4000, ".go");
        fermer(s);
        serveur(s, "Un courrier de Lyra, avec objets et argent", "courrier", 1500);
        commande(s, "/mail : le Relais postal", "mail", 3500);
        geste(s, "Le courrier et ses objets", 5000, ".post .row");
        fermer(s);
    }

    private static void contrats(List<FilmStep> s) {
        aller(s, "M8 : les Contrats", 22.5, 401.5, 0, 0);
        serveur(s, "Pools construits, Contrats tirés", "contrats", 500);
        serveur(s, "Un Tableau et une plaque d'Ordre", "panneaux", 2000);
        commande(s, "Le livre des Chroniques", "skz chronicles book", 3000);
        fermer(s);
        ouvrir(s, "Le menu Échap", mc -> mc.pauseGame(false), 3000);
        s.add(etape("La carte des Contrats", mc -> act(mc, ".tile .nm::" + said("book.tab.contracts"))).hold(4500));
        geste(s, "Livrer un Contrat", 3500, ".go");
        geste(s, "Contrats de la semaine", 3000, "1@.ents button");
        geste(s, "Réputation des trois Ordres", 3500, "2@.ents button");
        s.add(etape("Échap ramène au menu", mc -> keyOnScreen(mc, 256)).hold(1500));
        fermer(s);
        bloc(s, "Le Tableau des Contrats", Lot4Plan.TABLEAU, 3500);
        fermer(s);
        aller(s, "La plaque de l'Ordre de la Sève", 25.5, 401.5, 0, 0);
        bloc(s, "Réputation, Contrats et paliers de l'Ordre", Lot4Plan.PLAQUE, 5000);
        fermer(s);
        aller(s, "Les classements", 36.5, 401.5, 0, -5);
        serveur(s, "Le Panthéon et ses classements", "classements", 3500);
        bloc(s, "Écran du Panthéon", Lot4Plan.PANTHEON, 3000);
        geste(s, "Classement des Contrats", 4500, ".ents button::ontra");
        fermer(s);
        s.add(etape("/skz contracts report", mc -> cmd(mc, "skz contracts report")).hold(1500));
        tchat(s, "Le rapport des pools", 4000);
    }
}
