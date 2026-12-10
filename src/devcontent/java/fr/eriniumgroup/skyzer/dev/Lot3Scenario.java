package fr.eriniumgroup.skyzer.dev;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

import java.util.ArrayList;
import java.util.List;

import static fr.eriniumgroup.skyzer.dev.FilmActions.*;

/** M5, M7 et M12 en jeu : Chroniques (livre, éditeur), terminaux automatiques, marché, journal des actions. */
final class Lot3Scenario implements FilmScenario {

    private static final BlockPos ORDER = new BlockPos(2, -60, 403);
    private static final BlockPos SHIPPING = new BlockPos(-2, -60, 403);
    private static final BlockPos CHEST = new BlockPos(0, -60, 403);

    private static final String NODE = "(function(){var n=document.querySelectorAll('.cv-node')[%d];if(!n){return;}"
            + "var r=n.getBoundingClientRect();var o={bubbles:true,button:0,clientX:r.x+r.width/2,clientY:r.y+r.height/2};"
            + "n.dispatchEvent(new MouseEvent('mousedown',o));window.dispatchEvent(new MouseEvent('mouseup',o));})()";

    @Override
    public String id() {
        return "lot3";
    }

    @Override
    public boolean login() {
        return true;
    }

    private static FilmStep etape(String legende, java.util.function.Consumer<Minecraft> action) {
        return FilmStep.of(legende, action).show(FilmActions::screenName);
    }

    private static void fermer(List<FilmStep> s) {
        s.add(etape("Échap", mc -> keyOnScreen(mc, 256)).hold(900));
    }

    private static void js(List<FilmStep> s, String legende, String script, int holdMs) {
        s.add(etape(legende, mc -> {
            if (mc.screen != null) {
                page(mc, script);
            }
        }).hold(holdMs));
    }

    private static void ouvrir(List<FilmStep> s, String legende, String command, int holdMs) {
        s.add(etape(legende, mc -> cmd(mc, command)).until(mc -> mc.screen != null).hold(holdMs));
    }

    private static void poser(List<FilmStep> s, String objet, BlockPos bloc, String legende) {
        s.add(etape(legende + " : l'objet en main", mc -> cmd(mc, "give @s " + objet)).hold(1200));
        s.add(etape(legende, mc -> {
            select(mc, objet);
            placeOnTop(mc, bloc.below());
        }).until(mc -> blockIs(mc, bloc, objet)).hold(1500));
    }

    private static String tab(String name) {
        return "document.querySelector('#tabs .tab[data-tab=" + name + "]').click()";
    }

    @Override
    public List<FilmStep> steps() {
        List<FilmStep> s = new ArrayList<>();
        s.add(etape("Connexion au monde", mc -> {}).until(mc -> mc.level != null && mc.player != null).hold(6000));
        s.add(etape("Écran d'accueil : Échap", mc -> { if (mc.screen != null) { keyOnScreen(mc, 256); } }).hold(1500));
        s.add(etape("Place face au chantier", mc -> {
            cmd(mc, "tp @s 0.5 -60 400.5 0 20");
            cmd(mc, "eco give Dev 1000");
        }).hold(2500));

        // ---- M7 : livre et éditeur
        ouvrir(s, "Le livre des Chroniques", "skz chronicles book", 5000);
        js(s, "Premier chapitre", "(function(){var c=document.querySelector('.chapter');if(c){c.click();}})()", 2500);
        js(s, "Fiche de la première quête", String.format(NODE, 0), 3500);
        js(s, "Fiche d'une autre quête", String.format(NODE, 2), 3500);
        fermer(s);
        ouvrir(s, "L'éditeur des Chroniques", "skz chronicles editor", 5000);
        js(s, "Une quête dans l'éditeur", String.format(NODE, 0), 4000);
        fermer(s);

        // ---- M5 : terminaux automatiques et marché
        poser(s, "skyzer_beyond:auto_order_terminal", ORDER, "Terminal d'achat automatique");
        s.add(etape("Écran du terminal d'achat automatique", mc -> useBlock(mc, ORDER)).until(mc -> mc.screen != null).hold(4500));
        js(s, "Onglet d'ajout", tab("add"), 2500);
        js(s, "Premier article", "(function(){var c=document.querySelector('.card');if(c){c.click();}})()", 3000);
        js(s, "Onglet statut", tab("status"), 2500);
        fermer(s);
        poser(s, "skyzer_beyond:auto_shipping_terminal", SHIPPING, "Terminal d'expédition automatique");
        s.add(etape("Écran d'expédition automatique", mc -> useBlock(mc, SHIPPING)).until(mc -> mc.screen != null).hold(4500));
        js(s, "Onglet statut", tab("status"), 2500);
        fermer(s);
        ouvrir(s, "Éditeur du Comptoir", "skz shop edit", 4500);
        js(s, "Un article", "(function(){var c=document.querySelector('.card, .art, .row');if(c){c.click();}})()", 3000);
        js(s, "Réglages du marché", "(function(){var b=document.getElementById('marketBtn');if(b){b.click();}})()", 4000);
        fermer(s);
        s.add(etape("/skz market du lingot de fer", mc -> cmd(mc, "skz market minecraft:iron_ingot")).hold(3500));

        // ---- M12 : journal
        poser(s, "minecraft:chest", CHEST, "Un coffre");
        s.add(etape("Ouvrir le coffre", mc -> useBlock(mc, CHEST)).until(mc -> mc.screen != null).hold(1500));
        s.add(etape("Y déposer du pain", mc -> quickMove(mc, "minecraft:bread")).hold(1500));
        fermer(s);
        s.add(etape("/skz inspect", mc -> cmd(mc, "skz inspect")).hold(1500));
        s.add(etape("Clic droit sur le coffre en mode inspection", mc -> {
            mc.player.getInventory().selected = 8;
            useBlock(mc, CHEST);
        }).hold(4000));
        s.add(etape("Fin du mode inspection", mc -> cmd(mc, "skz inspect")).hold(1500));
        s.add(etape("/skz lookup u:Dev t:1h", mc -> cmd(mc, "skz lookup u:Dev t:1h")).hold(5000));
        s.add(etape("/skz actionlog stats", mc -> cmd(mc, "skz actionlog stats")).hold(5000));
        s.add(etape("Le journal affiché en grand (tchat ouvert)",
                mc -> mc.setScreen(new net.minecraft.client.gui.screens.ChatScreen(""))).hold(5000));
        return s;
    }
}
