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

    private static void geste(List<FilmStep> s, String legende, int holdMs, String... gestes) {
        s.add(etape(legende, mc -> {
            if (mc.screen != null) {
                act(mc, gestes);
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
        geste(s, "Premier chapitre", 2500, ".ents button");
        geste(s, "Fiche de la première quête", 3500, ".cv-n");
        geste(s, "Fiche d'une autre quête", 3500, "2@.cv-n");
        fermer(s);
        ouvrir(s, "L'éditeur des Chroniques", "skz chronicles editor", 5000);
        geste(s, "Une quête dans l'éditeur", 4000, ".cv-n");
        fermer(s);

        // ---- M5 : terminaux automatiques et marché
        poser(s, "skyzer_beyond:auto_order_terminal", ORDER, "Terminal d'achat automatique");
        s.add(etape("Écran du terminal d'achat automatique", mc -> useBlock(mc, ORDER)).until(mc -> mc.screen != null).hold(4500));
        geste(s, "La page d'ajout", 2500, "1@.ents button");
        geste(s, "Premier article", 3000, ".grid .tile");
        geste(s, "La page des Messagers", 2500, "2@.ents button");
        fermer(s);
        poser(s, "skyzer_beyond:auto_shipping_terminal", SHIPPING, "Terminal d'expédition automatique");
        s.add(etape("Écran d'expédition automatique", mc -> useBlock(mc, SHIPPING)).until(mc -> mc.screen != null).hold(4500));
        geste(s, "La page des Messagers", 2500, "1@.ents button");
        fermer(s);
        ouvrir(s, "Éditeur du Comptoir", "skz shop edit", 4500);
        geste(s, "Un article", 3000, ".grid .tile");
        s.add(etape("Réglages du marché", mc -> act(mc, ".alts button::" + said("shop.editor.all_fields"))).hold(1200));
        s.add(etape("Réglages du marché", mc -> page(mc, "document.querySelector('.fields').lastElementChild.scrollIntoView({behavior:'smooth',block:'end'})")).hold(3500));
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
