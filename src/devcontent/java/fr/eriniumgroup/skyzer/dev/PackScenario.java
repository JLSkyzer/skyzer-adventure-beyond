package fr.eriniumgroup.skyzer.dev;

import net.minecraft.client.Minecraft;

import java.util.ArrayList;
import java.util.List;

import static fr.eriniumgroup.skyzer.dev.FilmActions.*;

/**
 * Essai sur le pack complet ({@code tools/pack/}) : un vrai client s'inscrit au Sceau, entre dans un monde normal et
 * reste au spawn le temps que spark mesure le serveur. Rejouable : un compte déjà inscrit passe par la connexion.
 */
final class PackScenario implements FilmScenario {

    private static final String MDP = "Ess@i-pack-42";

    @Override
    public String id() {
        return "pack";
    }

    @Override
    public boolean login() {
        return true;
    }

    private static boolean enJeu(Minecraft mc) {
        return mc.level != null && mc.player != null && mc.screen == null;
    }

    private static FilmStep etape(String legende, java.util.function.Consumer<Minecraft> action) {
        return FilmStep.of(legende, action).show(FilmActions::screenName);
    }

    private static FilmStep regard(String legende, float yaw, float pitch) {
        return etape(legende, mc -> {
            mc.player.setYRot(yaw);
            mc.player.setXRot(pitch);
        }).hold(5000);
    }

    @Override
    public List<FilmStep> steps() {
        List<FilmStep> s = new ArrayList<>();
        s.add(etape("Écran Sceau (inscription)", mc -> {}).until(mc -> screenIs(mc, "SceauScreen")).hold(3000));
        s.add(etape("Mot de passe", mc -> typeOnScreen(mc, MDP)).hold(1000));
        s.add(etape("Champ de confirmation", mc -> keyOnScreen(mc, 258)).hold(800));
        s.add(etape("Confirmation", mc -> typeOnScreen(mc, MDP)).hold(1000));
        s.add(etape("Entrée", mc -> keyOnScreen(mc, 257)).until(PackScenario::enJeu).hold(4000));
        s.add(etape("Chargement du terrain", mc -> {}).hold(30_000));
        s.add(regard("Vue au sud", 0f, 0f));
        s.add(regard("Vue à l'ouest", 90f, 0f));
        s.add(regard("Vue au nord", 180f, 0f));
        s.add(regard("Vue à l'est", 270f, 0f));
        s.add(regard("Vue du sol", 0f, 55f));
        s.add(etape("Mesure : le joueur reste au spawn", mc -> {}).hold(75_000));
        s.add(etape("Fin", mc -> {}).hold(1500));
        return s;
    }
}
