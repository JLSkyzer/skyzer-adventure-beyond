package fr.eriniumgroup.skyzer.dev;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

import java.util.ArrayList;
import java.util.List;

import static fr.eriniumgroup.skyzer.dev.FilmActions.*;

/**
 * M4 — Comptoir et Messagers manuels. Trois variantes : {@code m4} (film complet), {@code m4r1} et {@code m4r2}
 * (critère 15 : commande, arrêt du serveur en plein vol, relance sur le même monde, reprise du vol).
 * Les clics dans les pages passent par le DOM de la page ({@link FilmActions#page}), comme une souris.
 * Vitesse des Messagers du film : 40 blocs/s (réglage serveur posé par film.ps1), soit 75 s pour 3 000 blocs.
 */
final class M4Scenario implements FilmScenario {

    private static final BlockPos COMPTOIR = new BlockPos(0, -60, 403);
    private static final BlockPos TERMINAL = new BlockPos(2997, -60, 400);
    private static final BlockPos NEAR = new BlockPos(400, -60, 400);
    private static final BlockPos NETHER_TERMINAL = new BlockPos(0, 63, 52);

    private static final String CLICK_IRON = "(function(){var c=document.querySelectorAll('.card');for(var i=0;i<c.length;i++){"
            + "if(/iron|fer/i.test(c[i].textContent)){c[i].click();return;}}})()";
    private static final String QTY_10 = "(function(){var i=document.querySelector('.buyrow input.qty');i.value='10';"
            + "i.dispatchEvent(new Event('input'));})()";
    private static final String QTY_5 = QTY_10.replace("'10'", "'5'");
    private static final String QTY_2 = QTY_10.replace("'10'", "'2'");
    private static final String ADD = "document.querySelector('.buyrow .engrenage').click()";
    private static final String PAY = "document.querySelector('.cart .foot .engrenage').click()";
    private static final String SELL_ALL = "document.querySelector('.sell .foot .seve').click()";

    private final String id;

    M4Scenario(String id) {
        this.id = id;
    }

    @Override
    public String id() {
        return id;
    }

    @Override
    public boolean login() {
        return true;
    }

    private static FilmStep etape(String legende, java.util.function.Consumer<Minecraft> action) {
        return FilmStep.of(legende, action).show(FilmActions::screenName);
    }

    private static boolean enJeu(Minecraft mc) {
        return mc.level != null && mc.player != null && mc.screen == null;
    }

    private static boolean ecranOuvert(Minecraft mc) {
        return mc.screen != null;
    }

    private static void tab(Minecraft mc, String name) {
        page(mc, "document.querySelector('#tabs .tab[data-tab=" + name + "]').click()");
    }

    private static boolean bufferRempli(Minecraft mc) {
        if (!screenIs(mc, "TerminalScreen")) {
            return false;
        }
        var m = mc.player.containerMenu;
        for (int i = 0; i < 18 && i < m.slots.size(); i++) {
            if (!m.slots.get(i).getItem().isEmpty()) {
                return true;
            }
        }
        return false;
    }

    private static void poser(List<FilmStep> s, String objet, BlockPos support, BlockPos bloc, String blocId, String legende) {
        s.add(etape(legende + " : l'objet en main", mc -> {
            cmd(mc, "give @s " + objet);
        }).hold(1200));
        s.add(etape(legende, mc -> {
            select(mc, objet);
            placeOnTop(mc, support);
        }).until(mc -> blockIs(mc, bloc, blocId)).hold(2200));
    }

    /** Commandes de relevé des chunks forcés, avec le message dans le tchat (écran fermé). */
    private static void releve(List<FilmStep> s, String moment) {
        s.add(etape("Relevé des chunks forcés (" + moment + ") : /forceload query", mc -> {
            if (mc.screen != null) {
                keyOnScreen(mc, 256);
            }
        }).hold(900));
        s.add(etape("/forceload query puis /skz messenger chunks (" + moment + ")", mc -> {
            cmd(mc, "forceload query");
            cmd(mc, "skz messenger chunks");
        }).hold(3500));
    }

    private static void ouvrirStatut(List<FilmStep> s, BlockPos term, String legende, int holdMs) {
        s.add(etape("Retour au terminal", mc -> tpLook(mc, 3000.5, -60, 400.5, 90, 12)).hold(1200));
        s.add(etape(legende, mc -> useBlock(mc, term)).until(mc -> screenIs(mc, "TerminalScreen")).hold(2500));
        s.add(etape(legende + " : onglet Statut", mc -> tab(mc, "status")).hold(holdMs));
    }

    @Override
    public List<FilmStep> steps() {
        return switch (id) {
            case "m4r1" -> restart1();
            case "m4r2" -> restart2();
            default -> complet();
        };
    }

    // ------------------------------------------------------------------ commande partagée : Comptoir, terminal à 3 000
    private static void preparer(List<FilmStep> s) {
        s.add(etape("Connexion au monde", mc -> {}).until(mc -> mc.level != null && mc.player != null).hold(6000));
        s.add(etape("Écran d'accueil du staff : Échap", mc -> { if (mc.screen != null) { keyOnScreen(mc, 256); } }).hold(1500));
        s.add(etape("Staff : 1 000 Éclats, Comptoir et terminaux en main", mc -> {
            cmd(mc, "tp @s 0.5 -60 400.5 0 20");
            cmd(mc, "eco give Dev 1000");
        }).hold(2500));
    }

    private static void commanderLoin(List<FilmStep> s, int qty) {
        s.add(etape("On se rend à 3 000 blocs du Comptoir", mc -> tpLook(mc, 3000.5, -60, 400.5, 90, 12))
                .until(mc -> !air(mc, TERMINAL.below())).hold(2500));
        poser(s, "skyzer_beyond:terminal_commande", TERMINAL.below(), TERMINAL, "skyzer_beyond:terminal_commande",
                "Pose du terminal de commande à x = 2997");
        s.add(etape("Clic droit : l'écran du terminal", mc -> useBlock(mc, TERMINAL))
                .until(mc -> screenIs(mc, "TerminalScreen")).hold(4000));
        s.add(etape("Fiche du lingot de fer : frais de port compris", mc -> page(mc, CLICK_IRON)).hold(3500));
        s.add(etape("Quantité " + qty, mc -> page(mc, qty == 5 ? QTY_5 : QTY_2)).hold(1500));
        s.add(etape("Ajout au panier", mc -> page(mc, ADD)).hold(3000));
        s.add(etape("Paiement : prix + port", mc -> page(mc, PAY)).hold(1500));
    }

    // ------------------------------------------------------------------ film complet
    private List<FilmStep> complet() {
        List<FilmStep> s = new ArrayList<>();
        preparer(s);
        s.add(etape("Un second Comptoir en altitude (pour l'essai inter-dimension)", mc -> cmd(mc, "setblock 0 62 403 skyzer_beyond:comptoir"))
                .hold(1500));
        poser(s, "skyzer_beyond:comptoir", COMPTOIR.below(), COMPTOIR, "skyzer_beyond:comptoir", "Le staff pose un Comptoir (critère 20 : permis)");
        s.add(etape("/balance : 1 000 Éclats", mc -> cmd(mc, "balance")).hold(2500));

        // ---- critère 12 : achat direct
        s.add(etape("Clic droit : le Comptoir s'ouvre sur place", mc -> useBlock(mc, COMPTOIR)).until(M4Scenario::ecranOuvert).hold(4500));
        s.add(etape("Fiche du lingot de fer", mc -> page(mc, CLICK_IRON)).hold(3500));
        s.add(etape("Quantité 10", mc -> page(mc, QTY_10)).hold(2000));
        s.add(etape("Ajout au panier", mc -> page(mc, ADD)).hold(3000));
        s.add(etape("Paiement : achat direct", mc -> page(mc, PAY)).until(mc -> has(mc, "minecraft:iron_ingot")).hold(3500));
        s.add(etape("Onglet Vendre : les objets du joueur", mc -> tab(mc, "sell")).hold(3500));
        s.add(etape("Tout vendre", mc -> page(mc, SELL_ALL)).hold(3500));
        s.add(etape("Onglet Mes commandes : l'historique", mc -> tab(mc, "orders")).hold(3500));
        s.add(etape("Échap puis /balance", mc -> { keyOnScreen(mc, 256); cmd(mc, "balance"); }).hold(3000));

        // ---- éditeur
        s.add(etape("Maj enfoncée", mc -> sneak(mc, true)).hold(1200));
        s.add(etape("Maj + clic droit : l'éditeur du catalogue (staff)", mc -> useBlock(mc, COMPTOIR))
                .until(mc -> screenIs(mc, "ShopEditorScreen")).hold(4000));
        s.add(etape("Sélection d'un article", mc -> page(mc, "document.querySelector('#rows .row').click()")).hold(3000));
        s.add(etape("Prix d'achat passé à 3,00", mc -> page(mc, "(function(){var i=document.querySelectorAll('#form input')[6];"
                + "i.value='3,00';i.dispatchEvent(new Event('input'));})()")).hold(2500));
        s.add(etape("Enregistrer : le JSON est réécrit et rechargé", mc -> page(mc, "document.getElementById('save').click()")).hold(3500));
        s.add(etape("Échap", mc -> { keyOnScreen(mc, 256); sneak(mc, false); }).hold(1200));
        s.add(etape("/skz shop reload", mc -> cmd(mc, "skz shop reload")).hold(3000));

        // ---- critères 13, 14, 15 (partie visible) : terminal à 3 000 blocs
        commanderLoin(s, 5);
        s.add(etape("Échap : on recule de 13 blocs et on regarde le Messager partir (vers l'ouest)", mc -> {
            keyOnScreen(mc, 256);
            tpLook(mc, 3010.5, -60, 400.5, 90, -14);
        }).hold(6500));
        releve(s, "départ");
        ouvrirStatut(s, TERMINAL, "Statut pendant l'ALLER", 22000);
        releve(s, "mi-ALLER");
        ouvrirStatut(s, TERMINAL, "Statut à mi-ALLER", 32000);
        releve(s, "RETOUR");
        ouvrirStatut(s, TERMINAL, "Statut pendant le RETOUR", 55000);
        s.add(etape("Échap : on recule et on guette le retour du Messager", mc -> { keyOnScreen(mc, 256); tpLook(mc, 3010.5, -60, 400.5, 90, -14); })
                .hold(14000));
        s.add(etape("Retour au terminal", mc -> tpLook(mc, 3000.5, -60, 400.5, 90, 12)).hold(1200));
        s.add(etape("Le terminal s'ouvre : le tampon contient la commande", mc -> useBlock(mc, TERMINAL))
                .until(M4Scenario::bufferRempli).hold(4000));
        s.add(etape("Maj + clic : les objets du tampon vers l'inventaire", mc -> quickMove(mc, "minecraft:iron_ingot")).hold(3000));
        s.add(etape("Échap", mc -> keyOnScreen(mc, 256)).hold(800));

        // ---- vol visible : un terminal à 400 blocs du Comptoir (vitesse du film : 40 blocs/s, 10 s par jambe)
        s.add(etape("On va poser un terminal de commande à 400 blocs du Comptoir", mc -> tpLook(mc, 403.5, -60, 400.5, 90, 10))
                .until(mc -> !air(mc, NEAR.below())).hold(2500));
        poser(s, "skyzer_beyond:terminal_commande", NEAR.below(), NEAR, "skyzer_beyond:terminal_commande", "Pose du terminal de commande à x = 400");
        s.add(etape("Le terminal s'ouvre", mc -> useBlock(mc, NEAR)).until(mc -> screenIs(mc, "TerminalScreen")).hold(3000));
        s.add(etape("Fiche du lingot de fer : frais de port compris", mc -> page(mc, CLICK_IRON)).hold(3500));
        s.add(etape("Quantité 5", mc -> page(mc, QTY_5)).hold(1500));
        s.add(etape("Ajout au panier", mc -> page(mc, ADD)).hold(2500));
        s.add(etape("Paiement : prix + port", mc -> page(mc, PAY)).hold(2500));
        s.add(etape("Onglet Statut : le Messager attend, puis part", mc -> tab(mc, "status")).hold(3000));
        s.add(etape("Échap : on recule de 10 blocs, le Messager décolle du terminal", mc -> {
            keyOnScreen(mc, 256);
            tpLook(mc, 413.5, -60, 400.5, 90, -14);
        }).hold(6000));
        s.add(etape("On rejoint le Comptoir : le Messager arrive de l'est (statut : distance et temps)", mc -> tpLook(mc, -6.5, -60, 400.5, -90, -8))
                .hold(16000));
        s.add(etape("Retour au terminal", mc -> tpLook(mc, 403.5, -60, 400.5, 90, 10)).hold(1500));
        s.add(etape("Le terminal : le tampon contient la commande", mc -> useBlock(mc, NEAR)).until(M4Scenario::bufferRempli).hold(4000));
        s.add(etape("Maj + clic : les objets du tampon vers l'inventaire", mc -> quickMove(mc, "minecraft:iron_ingot")).hold(3000));
        s.add(etape("Échap", mc -> keyOnScreen(mc, 256)).hold(800));

        // ---- critère 16 : inter-dimension (terminal dans le Nether, Comptoirs dans l'Overworld)
        s.add(etape("Dans le Nether", mc -> cmd(mc, "execute in minecraft:the_nether run tp @s 0.5 66 36.5 0 15"))
                .until(mc -> inDimension(mc, "the_nether")).hold(6000));
        s.add(etape("Plateforme dégagée", mc -> {
            cmd(mc, "execute in minecraft:the_nether run fill -8 63 10 8 92 64 minecraft:air");
            cmd(mc, "execute in minecraft:the_nether run fill -8 62 10 8 62 64 minecraft:stone");
        }).hold(1500));
        s.add(etape("On se pose sur la plateforme, devant le futur terminal", mc -> cmd(mc, "tp @s 0.5 63 49.5 0 15")).hold(1500));
        poser(s, "skyzer_beyond:terminal_commande", NETHER_TERMINAL.below(), NETHER_TERMINAL, "skyzer_beyond:terminal_commande",
                "Terminal de commande dans le Nether");
        s.add(etape("Le terminal s'ouvre", mc -> useBlock(mc, NETHER_TERMINAL)).until(mc -> screenIs(mc, "TerminalScreen")).hold(3500));
        s.add(etape("Fiche : forfait inter-dimension et port plus élevés", mc -> page(mc, CLICK_IRON)).hold(4000));
        s.add(etape("Ajout au panier", mc -> page(mc, ADD)).hold(3000));
        s.add(etape("Paiement", mc -> page(mc, PAY)).hold(2500));
        s.add(etape("Échap : on recule de 14 blocs et on attend l'éclat violet à mi-parcours", mc -> {
            keyOnScreen(mc, 256);
            tpLook(mc, 0.5, 63, 36.5, 0, -8);
        }).hold(40000));
        s.add(etape("Le Messager disparaît dans l'éclat", mc -> {}).hold(7000));
        s.add(etape("On revient au terminal", mc -> tpLook(mc, 0.5, 63, 49.5, 0, 12)).hold(1200));
        s.add(etape("Statut après l'éclat", mc -> useBlock(mc, NETHER_TERMINAL)).until(mc -> screenIs(mc, "TerminalScreen")).hold(2500));
        s.add(etape("Onglet Statut", mc -> tab(mc, "status")).hold(4000));
        s.add(etape("Échap", mc -> keyOnScreen(mc, 256)).hold(800));

        // ---- critère 20 : un joueur non staff
        s.add(etape("Retour dans l'Overworld", mc -> cmd(mc, "execute in minecraft:overworld run tp @s 0.5 -60 400.5 0 25"))
                .until(mc -> inDimension(mc, "overworld")).hold(2500));
        s.add(etape("Préparation : un Comptoir en main, une TNT amorcée près du Comptoir", mc -> {
            cmd(mc, "give @s skyzer_beyond:comptoir");
            cmd(mc, "summon minecraft:tnt 0.5 -60 404.5 {Fuse:130}");
        }).hold(1500));
        s.add(etape("Dev perd ses droits de staff (/deop)", mc -> cmd(mc, "deop Dev")).hold(2000));
        s.add(etape("Non staff : poser un Comptoir est refusé", mc -> {
            select(mc, "skyzer_beyond:comptoir");
            placeOnTop(mc, new BlockPos(3, -61, 403));
        }).hold(3000));
        s.add(etape("Non staff : casser le Comptoir au clic gauche maintenu", mc -> attack(mc, true)).hold(4000));
        s.add(etape("La TNT explose à côté du Comptoir", mc -> {}).hold(4500));
        s.add(etape("Le Comptoir est intact", mc -> attack(mc, false)).until(mc -> blockIs(mc, COMPTOIR, "skyzer_beyond:comptoir")).hold(2500));
        s.add(etape("Fin", mc -> {}).hold(1500));
        return s;
    }

    // ------------------------------------------------------------------ critère 15 : commande puis arrêt du serveur
    private List<FilmStep> restart1() {
        List<FilmStep> s = new ArrayList<>();
        preparer(s);
        poser(s, "skyzer_beyond:comptoir", COMPTOIR.below(), COMPTOIR, "skyzer_beyond:comptoir", "Comptoir posé");
        commanderLoin(s, 5);
        s.add(etape("Onglet Statut : le Messager est parti", mc -> tab(mc, "status")).hold(3500));
        s.add(etape("Statut avant l'arrêt du serveur (temps restant)", mc -> {}).hold(12000));
        s.add(etape("Statut : encore quelques secondes avant l'arrêt", mc -> {}).hold(4000));
        s.add(etape("Fin : le serveur s'arrête pendant l'ALLER", mc -> {}).hold(1500));
        return s;
    }

    private List<FilmStep> restart2() {
        List<FilmStep> s = new ArrayList<>();
        s.add(etape("Reconnexion au monde relancé", mc -> {}).until(mc -> mc.level != null && mc.player != null).hold(6000));
        s.add(etape("Écran d'accueil : Échap", mc -> { if (mc.screen != null) { keyOnScreen(mc, 256); } }).hold(1500));
        s.add(etape("Retour au terminal", mc -> tpLook(mc, 3000.5, -60, 400.5, 90, 12)).hold(3000));
        ouvrirStatut(s, TERMINAL, "Statut juste après la relance : le vol reprend où il était", 6000);
        s.add(etape("Statut un peu plus tard", mc -> {}).hold(15000));
        s.add(etape("Échap", mc -> keyOnScreen(mc, 256)).hold(500));
        s.add(etape("Attente du retour du Messager", mc -> {}).hold(110000));
        s.add(etape("Le terminal s'ouvre : le tampon contient la commande", mc -> useBlock(mc, TERMINAL))
                .until(M4Scenario::bufferRempli).hold(4000));
        s.add(etape("Fin", mc -> {}).hold(1500));
        return s;
    }
}
