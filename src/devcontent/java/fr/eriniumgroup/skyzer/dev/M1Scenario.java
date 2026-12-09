package fr.eriniumgroup.skyzer.dev;

import net.minecraft.client.Minecraft;

import java.util.ArrayList;
import java.util.List;

import static fr.eriniumgroup.skyzer.dev.FilmActions.*;

/**
 * M1 — le Sceau en jeu. {@code m1} : inscription pendant la connexion (accents, Tab, Entrée), reconnexion sans écran
 * (session). {@code m1b} (session coupée par la configuration) : inscription, mauvais mot de passe, 5 échecs, verrou IP,
 * puis délai de 60 s sans saisie.
 */
final class M1Scenario implements FilmScenario {

    private static final String MDP = "Ess@i-éàç-42";
    private final boolean rigoureux;

    M1Scenario(boolean rigoureux) {
        this.rigoureux = rigoureux;
    }

    @Override
    public String id() {
        return rigoureux ? "m1b" : "m1";
    }

    @Override
    public boolean login() {
        return true;
    }

    private static FilmStep etape(String legende, java.util.function.Consumer<Minecraft> action) {
        return FilmStep.of(legende, action).show(FilmActions::screenName);
    }

    private static boolean sceau(Minecraft mc) {
        return screenIs(mc, "SceauScreen");
    }

    private static boolean enJeu(Minecraft mc) {
        return mc.level != null && mc.player != null && mc.screen == null;
    }

    private static boolean deconnecte(Minecraft mc) {
        return screenIs(mc, "DisconnectedScreen");
    }

    @Override
    public List<FilmStep> steps() {
        List<FilmStep> s = new ArrayList<>();
        s.add(etape("L'écran Sceau s'ouvre pendant la connexion (inscription)", mc -> {}).until(M1Scenario::sceau).hold(3000));
        s.add(etape("Saisie du mot de passe (lettres accentuées)", mc -> typeOnScreen(mc, MDP)).hold(2000));
        s.add(etape("Clic sur le champ de confirmation", mc -> clickAt(mc, 640, 430)).hold(800));
        s.add(etape("Confirmation du mot de passe", mc -> typeOnScreen(mc, MDP)).hold(1500));
        s.add(etape("Entrée : inscription", mc -> keyOnScreen(mc, 257)).until(M1Scenario::enJeu).hold(4000));
        if (!rigoureux) {
            s.add(etape("Déconnexion puis reconnexion : la session évite l'écran", FilmActions::connect)
                    .until(M1Scenario::enJeu).hold(4000));
            s.add(etape("Fin", mc -> {}).hold(1500));
            return s;
        }
        s.add(etape("Reconnexion (session coupée) : écran de connexion", FilmActions::connect).until(M1Scenario::sceau).hold(2500));
        s.add(etape("Un mauvais mot de passe : 4 essais restants", mc -> { typeOnScreen(mc, "mauvais"); keyOnScreen(mc, 257); }).hold(4000));
        for (int i = 2; i <= 5; i++) {
            s.add(etape("Mauvais mot de passe n° " + i, mc -> { typeOnScreen(mc, "mauvais"); keyOnScreen(mc, 257); })
                    .hold(i == 5 ? 500 : 2500));
        }
        s.add(etape("Après 5 échecs : déconnexion avec le motif", mc -> {}).until(M1Scenario::deconnecte).hold(4000));
        s.add(etape("Reconnexion immédiate : verrou IP avec la durée", FilmActions::connect).until(M1Scenario::deconnecte).hold(4000));
        s.add(etape("Attente de la fin du verrou (65 s)", mc -> {}).hold(65_000));
        s.add(etape("Nouvelle connexion : écran de connexion", FilmActions::connect).until(M1Scenario::sceau).hold(1000));
        s.add(etape("Aucune saisie pendant 70 s : coupure par le Sceau avec son motif", mc -> {})
                .until(M1Scenario::deconnecte).hold(4000));
        s.add(etape("Fin", mc -> {}).hold(1500));
        return s;
    }
}
