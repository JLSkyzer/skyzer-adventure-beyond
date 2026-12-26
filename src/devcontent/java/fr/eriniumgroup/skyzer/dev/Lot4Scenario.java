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
 * Plaque, classements, rapport ; Vigie sur un réseau AE2. Les données viennent de {@link FilmServer} ({@code /skzfilm}).
 * Commande : {@code film.ps1 -Jalon lot4 -ArgsGradle '-PsansOptionnels -PavecAe2'}.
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

    private static void js(List<FilmStep> s, String legende, String script, int holdMs) {
        s.add(etape(legende, mc -> {
            if (mc.screen != null) {
                page(mc, script);
            }
        }).hold(holdMs));
    }

    private static String click(String selector) {
        return "(function(){var e=document.querySelector('" + selector + "');if(e){e.click();}})()";
    }

    private static String fill(String selector, String value) {
        return "(function(){var e=document.querySelector('" + selector + "');if(e){e.value='" + value
                + "';e.dispatchEvent(new Event('input',{bubbles:true}));}})()";
    }

    private static String tabBook(String id) {
        return "(function(){var t=Kit.t('skyzer_beyond.book.tab." + id + "');Array.prototype.forEach.call("
                + "document.querySelectorAll('.kit-tabs .tab'),function(e){if(e.textContent===t){e.click();}});})()";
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

    private static boolean lampe(Minecraft mc, boolean allumee) {
        var state = mc.level.getBlockState(Lot4Plan.LAMPE);
        return state.hasProperty(RedstoneLampBlock.LIT) && state.getValue(RedstoneLampBlock.LIT) == allumee;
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
        vigie(s);
        return s;
    }

    private static void echange(List<FilmStep> s) {
        serveur(s, "M6 : Lyra demande un échange", "demande", 1000);
        tchat(s, "La demande reçue, avec ses boutons", 3000);
        s.add(etape("/trade accept Lyra", mc -> cmd(mc, "trade accept Lyra"))
                .until(mc -> screenIs(mc, "TradeScreen")).hold(2500));
        serveur(s, "Lyra pose son offre et de l'argent", "offre", 2500);
        s.add(etape("Dev propose ses émeraudes", mc -> quickMove(mc, "minecraft:emerald")).hold(1200));
        js(s, "Dev ajoute 40 Éclats",
                "(function(){document.getElementById('amount').value='40';document.getElementById('set').click();})()", 4000);
        js(s, "Dev se dit prêt", click("#go"), 1500);
        serveur(s, "Lyra se dit prête", "valider", 1800);
        js(s, "Dev confirme", click("#go"), 1500);
        s.add(etape("Lyra confirme : échange conclu", mc -> {
            FilmAcks.expect("valider");
            cmd(mc, "skzfilm valider");
        }).until(mc -> FilmAcks.received("valider") && mc.screen == null).hold(3000));
    }

    private static void etals(List<FilmStep> s) {
        serveur(s, "Les Étals de Lyra et d'Orin, approvisionnés", "etals", 300);
        aller(s, "L'Étal de Lyra", 3.5, 401.5, 0, 25);
        bloc(s, "Vue d'un acheteur", Lot4Plan.ETAL_LYRA, 4500);
        js(s, "Acheter un lot de fer", click(".offer .kit-btn.seve"), 3500);
        fermer(s);

        aller(s, "L'emplacement de son propre Étal", 7.5, 401.5, 0, 30);
        serveur(s, "Un Étal en main", "main_etal", 800);
        s.add(etape("Poser son Étal devant un coffre rempli", mc -> {
            mc.player.getInventory().selected = 0;
            placeOnTop(mc, Lot4Plan.ETAL_DEV.below());
        }).until(mc -> blockIs(mc, Lot4Plan.ETAL_DEV, "skyzer_beyond:stall")).hold(1500));
        bloc(s, "Écran de gestion de l'Étal", Lot4Plan.ETAL_DEV, 4000);
        js(s, "Nommer l'Étal", "(function(){document.getElementById('manage').scrollIntoView();"
                + "document.getElementById('name').value='Atelier de Dev';document.getElementById('rename').click();})()", 2000);
        js(s, "Choisir un objet du coffre", click("#storage .pick"), 1500);
        js(s, "Lot de 16", fill("#lot", "16"), 600);
        js(s, "Prix du lot", fill("#price", "3,50"), 1200);
        js(s, "Ajouter l'offre", click("#add"), 1500);
        js(s, "L'offre est en vente", "(function(){document.querySelector('.scroll').scrollTop=0;})()", 3500);
        fermer(s);
        aller(s, "Les trois Étals", 7.5, 398.5, 0, 12);
        commande(s, "/stalls : l'annuaire", "stalls", 5500);
        fermer(s);
    }

    private static void courrierEtOrdres(List<FilmStep> s) {
        serveur(s, "Des ordres d'achat de Lyra et d'Orin", "ordres", 300);
        commande(s, "/orders : les ordres d'achat", "orders", 4500);
        js(s, "Livrer sur un ordre", "(function(){var b=Array.prototype.filter.call("
                + "document.querySelectorAll('#rows .kit-btn.seve'),function(e){return !e.disabled;})[0];"
                + "if(b){b.click();}})()", 4000);
        fermer(s);
        serveur(s, "Un courrier de Lyra, avec objets et argent", "courrier", 1500);
        commande(s, "/mail : le Relais postal", "mail", 3500);
        js(s, "Le courrier et ses objets", click(".mrow"), 5000);
        fermer(s);
    }

    private static void contrats(List<FilmStep> s) {
        aller(s, "M8 : les Contrats", 22.5, 401.5, 0, 0);
        serveur(s, "Pools construits, Contrats tirés", "contrats", 500);
        serveur(s, "Un Tableau et une plaque d'Ordre", "panneaux", 2000);
        commande(s, "Le livre des Chroniques", "skz chronicles book", 3000);
        js(s, "Onglet Contrats", tabBook("contracts"), 4500);
        js(s, "Livrer un Contrat", click(".card .kit-btn.seve"), 3500);
        js(s, "Contrats de la semaine", click("#views button[data-view=weekly]"), 3000);
        js(s, "Réputation des trois Ordres", click("#views button[data-view=orders]"), 3500);
        fermer(s);
        bloc(s, "Le Tableau des Contrats", Lot4Plan.TABLEAU, 3500);
        fermer(s);
        aller(s, "La plaque de l'Ordre de la Sève", 25.5, 401.5, 0, 0);
        bloc(s, "Réputation, Contrats et paliers de l'Ordre", Lot4Plan.PLAQUE, 5000);
        fermer(s);
        aller(s, "Les classements", 36.5, 401.5, 0, -5);
        serveur(s, "Le Panthéon et ses classements", "classements", 3500);
        bloc(s, "Écran du Panthéon", Lot4Plan.PANTHEON, 3000);
        js(s, "Classement des Contrats", "(function(){var b=Array.prototype.filter.call("
                + "document.querySelectorAll('button'),function(e){return /ontra[tc]/.test(e.textContent);})[0];"
                + "if(b){b.click();}})()", 4500);
        fermer(s);
        s.add(etape("/skz contracts report", mc -> cmd(mc, "skz contracts report")).hold(1500));
        tchat(s, "Le rapport des pools", 4000);
    }

    private static void vigie(List<FilmStep> s) {
        aller(s, "M11 : la Vigie", 52.5, 401.5, 0, 30);
        serveur(s, "Un réseau AE2 : énergie créative et ME Chest", "reseau", 1500);
        s.add(etape("Poser la Vigie sur le réseau", mc -> {
            mc.player.getInventory().selected = 0;
            placeOnTop(mc, Lot4Plan.VIGIE.below());
        }).until(mc -> blockIs(mc, Lot4Plan.VIGIE, "skyzer_beyond:stock_watcher")).hold(1500));
        serveur(s, "Une lampe sur la Vigie", "lampe", 800);
        serveur(s, "Du stock dans le réseau", "stock", 1500);
        bloc(s, "Réglages de la Vigie", Lot4Plan.VIGIE, 3500);
        js(s, "Ajouter une condition", click("#editor .kit-btn.seve"), 3000);
        js(s, "Choisir le lingot de fer", "(function(){var r=Array.prototype.filter.call("
                + "document.querySelectorAll('#results .res'),function(e){return /(fer|iron)/i.test(e.textContent);})[0];"
                + "if(r){r.click();}})()", 1500);
        js(s, "Seuil : plus de 1 000", fill(".cond input.num", "1000"), 1500);
        js(s, "Enregistrer", click("#save"), 3500);
        fermer(s);
        s.add(etape("1 500 fers en stock : la lampe s'allume", mc -> {}).until(mc -> lampe(mc, true)).hold(4000));
        serveur(s, "On retire 1 000 fers", "retrait", 300);
        s.add(etape("500 fers : la lampe s'éteint", mc -> {}).until(mc -> lampe(mc, false)).hold(3500));
        serveur(s, "On les remet", "depot", 300);
        s.add(etape("La lampe se rallume", mc -> {}).until(mc -> lampe(mc, true)).hold(3500));
        bloc(s, "Signal et quantité en direct", Lot4Plan.VIGIE, 5000);
        fermer(s);
    }
}
