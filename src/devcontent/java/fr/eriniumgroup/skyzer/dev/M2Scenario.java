package fr.eriniumgroup.skyzer.dev;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

import java.util.ArrayList;
import java.util.List;

import static fr.eriniumgroup.skyzer.dev.FilmActions.*;

/** M2 — l'économie : Borne (dépôt par Maj+clic, « Tout déposer », retrait avec virgule), /balance, /pay, /baltop. */
final class M2Scenario implements FilmScenario {

    /** Coordonnées en pixels réels (fenêtre du film), relevées sur les images du premier passage. */
    static final int DEPOSIT_ALL_X = 742, DEPOSIT_ALL_Y = 275;
    static final int TAB_Y = 188, TAB_WITHDRAW_X = 112, TAB_TRANSFER_X = 237, TAB_HISTORY_X = 349;
    static final int AMOUNT_X = 235, AMOUNT_Y = 291;

    private BlockPos borne;

    @Override
    public String id() {
        return "m2";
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

    @Override
    public List<FilmStep> steps() {
        List<FilmStep> s = new ArrayList<>();
        s.add(etape("Connexion au monde", mc -> {}).until(M2Scenario::enJeu).hold(2500));
        s.add(etape("En jeu : des Éclats donnés, une Borne posée devant le joueur", mc -> {
            cmd(mc, "give @s skyzer_beyond:bill_100 2");
            cmd(mc, "give @s skyzer_beyond:coin_10c 7");
            cmd(mc, "tp @s ~ ~ ~ 0 25");
        }).until(M2Scenario::enJeu).hold(2500));
        s.add(etape("Pose de la Borne", mc -> {
            borne = mc.player.blockPosition().offset(0, 0, 2);
            cmd(mc, "setblock ~ ~ ~2 skyzer_beyond:borne[facing=north]");
        }).until(mc -> blockIs(mc, borne, "skyzer_beyond:borne")).hold(2500));
        s.add(etape("Clic droit : l'écran de la Borne s'ouvre", mc -> useBlock(mc, borne))
                .until(mc -> screenIs(mc, "BorneScreen")).hold(3500));
        s.add(etape("Maj+clic des billets et des pièces vers la case de dépôt", mc -> quickMove(mc, "skyzer_beyond:")).hold(3500));
        s.add(etape("Une pièce de 5 de plus, puis « Tout déposer »", mc -> cmd(mc, "give @s skyzer_beyond:coin_5 1")).hold(1500));
        s.add(etape("Clic sur « Tout déposer »", mc -> clickAt(mc, DEPOSIT_ALL_X, DEPOSIT_ALL_Y)).hold(3000));
        s.add(etape("Retrait : clic sur le champ du montant", mc -> clickAt(mc, AMOUNT_X, AMOUNT_Y)).hold(1000));
        s.add(etape("Saisie de 155,60 avec la virgule", mc -> typeOnScreen(mc, "155,60")).hold(2500));
        s.add(etape("Entrée : retrait", mc -> keyOnScreen(mc, 257)).hold(3500));
        s.add(etape("Onglet Historique", mc -> clickAt(mc, TAB_HISTORY_X, TAB_Y)).hold(3500));
        s.add(etape("Échap puis /balance", mc -> { keyOnScreen(mc, 256); cmd(mc, "balance"); }).hold(3000));
        s.add(etape("/baltop", mc -> cmd(mc, "baltop")).hold(3000));
        s.add(etape("Fin", mc -> {}).hold(1500));
        return s;
    }
}
