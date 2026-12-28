package fr.eriniumgroup.skyzer.dev;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

import static fr.eriniumgroup.skyzer.dev.FilmActions.*;
import static fr.eriniumgroup.skyzer.dev.FilmKit.*;

/**
 * M18 à M20 en jeu : fonder un Équipage, le grader, sa Caisse, sa discussion ; poser la Balise, agrandir le Domaine, l'améliorer ;
 * une explosion et un étranger arrêtés à la frontière ; louer une Parcelle. Commande : {@code film.ps1 -Jalon lot10 -ArgsGradle '-PsansOptionnels'}.
 */
final class Lot10Scenario implements FilmScenario {

    private static final String CREW = "crew", DOMAIN = "domain", PLOT = "parcelle";

    @Override
    public String id() {
        return "lot10";
    }

    @Override
    public boolean login() {
        return true;
    }

    @Override
    public boolean titre() {
        return true;
    }

    @Override
    public List<FilmStep> steps() {
        List<FilmStep> s = new ArrayList<>();
        s.add(etape("Connexion au monde", mc -> {
            FilmRunner.couper(true);
            connect(mc);
        }).until(mc -> mc.level != null && mc.player != null).hold(5000));
        fermer(s);
        planCharge(s, "Une maison, des amis, et un voisin", "l10_monde", 0);
        planCharge(s, "Une maison, des amis, et un voisin", "l10_vue_maison", 3500);
        equipage(s);
        balise(s);
        frontiere(s);
        parcelle(s);
        faire(s, "", mc -> cmd(mc, "domain borders"), 200);
        planCharge(s, "Deux Domaines, chacun chez soi", "l10_vue_fin", 5000);
        return s;
    }

    // ---------------------------------------------------------------- pages

    /** Une page de la colonne de gauche, par la clé de son nom. */
    private static void entree(Minecraft mc, String key) {
        act(mc, ".ents button::" + said(key));
    }

    /** Glisse la souris sur la carte, d'une case à l'autre, en chunks depuis le centre : la carte montre 21 chunks sur son grand côté. */
    private static void glisser(Minecraft mc, int x0, int z0, int x1, int z1) {
        FilmActions.page(mc, "(function(){var m=document.getElementById('map');function ev(t,x,z){var r=m.getBoundingClientRect(),k=Math.max(r.width,r.height)/21;m.dispatchEvent(new MouseEvent(t,{bubbles:true,button:0,"
                + "clientX:r.left+r.width/2+x*k,clientY:r.top+r.height/2+z*k}));}"
                + "var x=" + x0 + ",z=" + z0 + ";ev('mousedown',x,z);while(x!==" + x1 + "||z!==" + z1 + "){if(x!==" + x1 + "){x+=x<" + x1 + "?1:-1;}else{z+=z<" + z1
                + "?1:-1;}ev('mousemove',x,z);}ev('mouseup',x,z);})()");
    }

    private static void ouvrir(List<FilmStep> s, String legende, String commande, String ecran, int holdMs) {
        souple(s, legende, mc -> cmd(mc, commande), mc -> webScreenIs(mc, ecran) && painted(mc), 20_000, holdMs, FilmActions::screenName);
    }

    private static void fermer(List<FilmStep> s) {
        faire(s, "", mc -> {
            if (mc.screen != null) {
                keyOnScreen(mc, 256);
            }
        }, 600);
    }

    private static void page(List<FilmStep> s, String legende, java.util.function.Consumer<Minecraft> action, Predicate<JsonObject> etat, int holdMs) {
        souple(s, legende, action, mc -> pageState(mc) instanceof JsonObject o && etat.test(o), 8_000, holdMs, Lot10Scenario::message);
    }

    /** Dernier mot du serveur dans la page : c'est lui qu'on relit dans le journal. */
    private static String message(Minecraft mc) {
        return pageState(mc) instanceof JsonObject o && o.get("message") instanceof JsonObject m && m.get("text") != null ? m.get("text").toString() : "";
    }

    private static JsonObject objet(JsonObject o, String key) {
        JsonElement e = o.get(key);
        return e instanceof JsonObject j ? j : new JsonObject();
    }

    private static int nombre(JsonObject o, String key) {
        return o.has(key) ? o.get(key).getAsInt() : 0;
    }

    /** Clic droit sur ce que vise le joueur. */
    private static void utiliser(Minecraft mc) {
        if (mc.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
            mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, hit);
            mc.player.swing(InteractionHand.MAIN_HAND);
        }
    }

    // ---------------------------------------------------------------- scènes

    private static void equipage(List<FilmStep> s) {
        ouvrir(s, "Fonder son Équipage", "crew", CREW, 1500);
        faire(s, "Un nom, un sigle", mc -> act(mc, ".ents button", "[data-f=name]>>Les Veilleurs"), 1100);
        faire(s, "Un nom, un sigle", mc -> act(mc, "[data-f=tag]>>VEIL"), 900);
        faire(s, "Un blason : la forme", mc -> act(mc, "2@.maker .picks:first-child .pick"), 800);
        faire(s, "Un blason : le motif", mc -> act(mc, "2@.maker .gap + .picks .pick"), 800);
        faire(s, "Un blason : ses couleurs", mc -> act(mc, ".maker .qs .chip", "4@.cp-palette .cp-s"), 1000);
        faire(s, "Un blason : ses couleurs", mc -> act(mc, "1@.maker .qs .chip", "7@.cp-palette .cp-s"), 1000);
        page(s, "Fondé", mc -> act(mc, ".go"), o -> o.has("crew"), 1500);
        serveur(s, "Lyra et Orin rejoignent", "l10_equipage", 2200);
        faire(s, "Un rang pour chacun", mc -> act(mc, ".rows .row::Lyra"), 1500);
        faire(s, "Un rang pour chacun", mc -> act(mc, ".card .chip::" + said("crew.ui.rank.second")), 1800);
        faire(s, "La Caisse commune", mc -> entree(mc, "crew.ui.view.vault"), 1200);
        faire(s, "La Caisse commune", mc -> act(mc, "[data-f=amount]>>12000", "[data-f=reason]>>Pour notre Balise"), 1200);
        faire(s, "La Caisse commune", mc -> act(mc, ".go"), 2200);
        faire(s, "Le Contrat de la semaine, à remplir ensemble", mc -> entree(mc, "crew.ui.view.contract"), 2500);
        faire(s, "Les réglages du Capitaine", mc -> entree(mc, "crew.ui.view.settings"), 2500);
        fermer(s);
        mode(s, "La discussion d'Équipage", "survival");
        serveur(s, "La discussion d'Équipage", "l10_balise", 700);
        faire(s, "La discussion d'Équipage : /c", mc -> cmd(mc, "c On s'installe ici ?"), 1200);
        serveur(s, "La discussion d'Équipage : /c", "l10_reponses", 2500);
    }

    private static void balise(List<FilmStep> s) {
        faire(s, "La Balise en main montre la terre qu'elle liera", mc -> mc.player.getInventory().selected = 0, 1500);
        faire(s, "Un clic dans le vide : pour l'Équipage", mc -> {
            mc.player.setXRot(-20);
            mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
        }, 1800);
        serveur(s, "Un clic au sol : posée", "l10_viser", 900);
        souple(s, "Un clic au sol : posée", Lot10Scenario::utiliser, mc -> !mc.player.getMainHandItem().is(item("skyzer_beyond:domain_beacon")), 5000, 2500);
        faire(s, "", mc -> cmd(mc, "domain borders"), 300);
        planCharge(s, "Le Domaine : 9 chunks protégés", "l10_vue_domaine", 4000);
        serveur(s, "Agrandir : choisir sur la carte, payer", "l10_materiaux", 200);
        ouvrir(s, "Agrandir : choisir sur la carte, payer", "domain", DOMAIN, 2500);
        faire(s, "Agrandir : choisir sur la carte, payer", mc -> glisser(mc, -1, -2, 1, -2), 1800);
        page(s, "Agrandir : choisir sur la carte, payer", mc -> act(mc, ".go"), o -> nombre(objet(o, "domain"), "size") > 9, 2000);
        faire(s, "Entretien : quelques Éclats par semaine, payables d'avance", mc -> act(mc, ".step button:last-child", ".step button:last-child"), 1500);
        faire(s, "Entretien : quelques Éclats par semaine, payables d'avance", mc -> act(mc, ".go"), 2000);
        faire(s, "Qui peut faire quoi", mc -> entree(mc, "domain.ui.view.access"), 2000);
        faire(s, "Qui peut faire quoi", mc -> act(mc, "7@.line4 .tog"), 1800);
        faire(s, "Améliorer la Balise", mc -> entree(mc, "domain.ui.view.beacon"), 1500);
        faire(s, "Améliorer la Balise", mc -> act(mc, ".body .row::" + said("domain.ui.up.watch")), 1800);
        faire(s, "La Veille prévient quand un étranger entre", mc -> act(mc, ".go"), 2200);
        faire(s, "L'Ancrage garde les machines en marche", mc -> act(mc, ".body .row::" + said("domain.ui.up.anchor")), 1500);
        faire(s, "L'Ancrage garde les machines en marche", mc -> act(mc, ".go"), 1800);
        faire(s, "L'Ancrage garde les machines en marche", mc -> act(mc, ".card .chip::" + said("domain.ui.choose_map")), 1200);
        faire(s, "L'Ancrage garde les machines en marche", mc -> glisser(mc, 0, 0, 1, 1), 2200);
        fermer(s);
        planCharge(s, "Douze chunks", "l10_vue_domaine", 3000);
    }

    private static void frontiere(List<FilmStep> s) {
        planCharge(s, "Un voisin mal intentionné", "l10_vue_mur", 1500);
        serveur(s, "Un voisin mal intentionné", "l10_tnt", 7500);
        faire(s, "Tout s'arrête net à la frontière", mc -> {}, 3000);
        faire(s, "", mc -> cmd(mc, "domain borders"), 200);
        mode(s, "", "survival");
        planCharge(s, "Et chez les autres ?", "l10_chez_nox", 1500);
        faire(s, "Impossible de casser", mc -> attack(mc, true), 2500);
        faire(s, "Impossible de casser", mc -> attack(mc, false), 1200);
        faire(s, "Impossible d'ouvrir", Lot10Scenario::utiliser, 2500);
    }

    private static void parcelle(List<FilmStep> s) {
        planCharge(s, "Une Parcelle à louer", "l10_parcelle", 1500);
        ouvrir(s, "Une Parcelle à louer", "domain plot", PLOT, 2500);
        faire(s, "Un clic pour signer", mc -> act(mc, ".go"), 3000);
        fermer(s);
        faire(s, "Dedans, on est chez soi", mc -> {
            mc.player.getInventory().selected = 0;
            utiliser(mc);
        }, 2200);
        serveur(s, "Dehors, non", "l10_hors_parcelle", 900);
        faire(s, "Dehors, non", Lot10Scenario::utiliser, 2200);
        serveur(s, "Louer chez soi aussi", "l10_chez_soi", 500);
        ouvrir(s, "Louer chez soi aussi", "domain", DOMAIN, 800);
        faire(s, "Louer chez soi aussi", mc -> entree(mc, "domain.ui.view.plots"), 900);
        faire(s, "Louer chez soi aussi", mc -> glisser(mc, -1, 1, 0, 1), 1200);
        faire(s, "Louer chez soi aussi", mc -> act(mc, "[data-f=plotname]>>L'Atelier"), 800);
        faire(s, "Louer chez soi aussi", mc -> act(mc, ".go"), 1500);
        faire(s, "Louer chez soi aussi", mc -> act(mc, "[data-f=price]>>60", "[data-f=deposit]>>100"), 1200);
        faire(s, "Louer chez soi aussi", mc -> act(mc, ".go"), 2500);
        fermer(s);
        ouvrir(s, "L'annuaire des Étals les affiche toutes", "stalls", "etals", 1200);
        faire(s, "L'annuaire des Étals les affiche toutes", mc -> act(mc, ".ents button:last-child"), 3000);
        fermer(s);
    }
}
