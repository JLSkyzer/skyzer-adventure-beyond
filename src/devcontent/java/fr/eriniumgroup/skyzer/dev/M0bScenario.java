package fr.eriniumgroup.skyzer.dev;

import net.minecraft.client.Minecraft;

import java.util.List;

import static fr.eriniumgroup.skyzer.dev.FilmActions.*;

/**
 * M0b — preuve en jeu du socle web : écran de démonstration en page MCEF (état du serveur, différences), texte hostile
 * affiché comme texte, repli natif « navigateur indisponible ». Les coordonnées de clic sont en pixels de fenêtre.
 */
final class M0bScenario implements FilmScenario {

    /** Position du bouton Ping et du champ d'écho (relevées sur la page à 1280 x 656 ; ajustées par essai). */
    static final double PING_X = 175, PING_Y = 369;

    @Override
    public String id() {
        return "m0b";
    }

    private static String etat(Minecraft mc) {
        return "écran=" + (mc.screen == null ? "aucun" : mc.screen.getClass().getSimpleName());
    }

    @Override
    public List<FilmStep> steps() {
        return List.of(
                FilmStep.of("Dev est connecté au serveur dédié (op)", mc -> cmd(mc, "gamemode creative @s"))
                        .hold(2000).show(M0bScenario::etat),
                FilmStep.of("/skz webtest : l'écran s'ouvre en page web dans le jeu", mc -> cmd(mc, "skz webtest"))
                        .until(mc -> screenIs(mc, "PageWebScreen")).hold(6000).show(M0bScenario::etat),
                FilmStep.of("Clic sur Ping : le serveur incrémente et envoie une différence", mc -> clickAt(mc, PING_X, PING_Y))
                        .hold(2000).show(M0bScenario::etat),
                FilmStep.of("Deux Ping de plus", mc -> { clickAt(mc, PING_X, PING_Y); clickAt(mc, PING_X, PING_Y); })
                        .hold(3000).show(M0bScenario::etat),
                FilmStep.of("Échap ferme l'écran", mc -> keyOnScreen(mc, 256))
                        .until(mc -> mc.screen == null).hold(1500).show(M0bScenario::etat),
                FilmStep.of("Un nom hostile (HTML et script) envoyé par le serveur",
                        mc -> cmd(mc, "skz webtest name </div><script>Kit.send('pwned')</script><b onmouseover=alert(1)>x"))
                        .until(mc -> screenIs(mc, "PageWebScreen")).hold(6000).show(M0bScenario::etat),
                FilmStep.of("Échap", mc -> keyOnScreen(mc, 256)).until(mc -> mc.screen == null).hold(1000).show(M0bScenario::etat),
                FilmStep.of("Navigateur indisponible : message natif avec Se déconnecter", mc -> cmd(mc, "skz webtest unavailable"))
                        .until(mc -> screenIs(mc, "WebUnavailableScreen")).hold(4000).show(M0bScenario::etat),
                FilmStep.of("Fin", mc -> {}).hold(1500).show(M0bScenario::etat));
    }
}
