package fr.eriniumgroup.skyzer.dev;

import net.minecraft.client.Minecraft;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.KeyMapping;

import java.util.ArrayList;
import java.util.List;

import static fr.eriniumgroup.skyzer.dev.FilmActions.*;

/**
 * Essai sur le pack complet ({@code tools/pack/}) : un vrai client s'inscrit au Sceau, entre dans un monde normal et
 * reste au spawn le temps que spark mesure le serveur. Rejouable : un compte déjà inscrit passe par la connexion.
 */
final class PackScenario implements FilmScenario {

    private static final String MDP = "Ess@i-pack-42";

    private final boolean carte;

    /** @param carte Domaines sur les cartes de Xaero, au lieu de la mesure au spawn */
    PackScenario(boolean carte) {
        this.carte = carte;
    }

    @Override
    public String id() {
        return carte ? "packcarte" : "pack";
    }

    @Override
    public boolean login() {
        return true;
    }

    private static boolean enJeu(Minecraft mc) {
        return mc.level != null && mc.player != null && !screenIs(mc, "SceauScreen") && !screenIs(mc, "ReceivingLevelScreen");
    }

    /** Une session encore valide fait entrer sans passer par le Sceau : ces étapes ne font alors rien. */
    private static void auSceau(Minecraft mc, Runnable action) {
        if (screenIs(mc, "SceauScreen")) {
            action.run();
        }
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
        s.add(etape("Écran Sceau (inscription)", mc -> {}).until(mc -> screenIs(mc, "SceauScreen") || enJeu(mc)).hold(3000));
        s.add(etape("Mot de passe", mc -> auSceau(mc, () -> typeOnScreen(mc, MDP))).hold(1000));
        s.add(etape("Champ de confirmation", mc -> auSceau(mc, () -> keyOnScreen(mc, 258))).hold(800));
        s.add(etape("Confirmation", mc -> auSceau(mc, () -> typeOnScreen(mc, MDP))).hold(1000));
        s.add(etape("Entrée", mc -> auSceau(mc, () -> keyOnScreen(mc, 257))).until(PackScenario::enJeu).hold(4000));
        s.add(etape("Chargement du terrain", mc -> {}).hold(30_000));
        s.add(etape("Page d'accueil refermée", mc -> {
            if (mc.screen != null) {
                keyOnScreen(mc, 256);
            }
        }).until(mc -> mc.screen == null).hold(2000));
        if (carte) {
            carte(s);
            return s;
        }
        s.add(regard("Vue au sud", 0f, 0f));
        s.add(regard("Vue à l'ouest", 90f, 0f));
        s.add(regard("Vue au nord", 180f, 0f));
        s.add(regard("Vue à l'est", 270f, 0f));
        s.add(regard("Vue du sol", 0f, 55f));
        s.add(etape("Mesure : le joueur reste au spawn", mc -> {}).hold(75_000));
        s.add(etape("Fin", mc -> {}).hold(1500));
        return s;
    }

    /** Un Domaine à soi, un voisin, et les cartes de Xaero. Le compte doit être opérateur. */
    private static void carte(List<FilmStep> s) {
        s.add(etape("Loin du spawn", mc -> cmd(mc, "gamemode spectator")).hold(1500));
        s.add(etape("En plein jour", mc -> cmd(mc, "time set noon")).hold(1500));
        s.add(etape("Loin du spawn", mc -> cmd(mc, "tp @s 5008 -30 5008 180 50")).hold(40_000));
        s.add(etape("Mon Domaine", mc -> cmd(mc, "skz domain give " + mc.player.getGameProfile().getName())).hold(2000));
        s.add(etape("Celui du voisin", mc -> cmd(mc, "execute positioned 5088 -60 5008 run skz domain give ChTa9700")).hold(2000));
        s.add(etape("Les frontières", mc -> cmd(mc, "domaine contour")).hold(5000));
        s.add(etape("La carte de Xaero", mc -> touche("gui.xaero_open_map")).until(mc -> screenIs(mc, "GuiMap")).hold(9000));
        s.add(etape("Survol : mon Domaine", mc -> souris(mc, .5, .5)).hold(3000));
        s.add(etape("Survol : le voisin", mc -> souris(mc, .5 + 80.0 * mc.getWindow().getGuiScale() / mc.getWindow().getScreenWidth(), .5)).hold(3000));
        s.add(etape("Fin", mc -> keyOnScreen(mc, 256)).hold(1500));
    }

    private static void touche(String nom) {
        for (KeyMapping k : Minecraft.getInstance().options.keyMappings) {
            if (k.getName().equals(nom)) {
                KeyMapping.click(k.getKey());
                return;
            }
        }
        throw new IllegalStateException("touche absente : " + nom);
    }

    /** Place la souris du jeu sans toucher à celle de Windows. */
    private static void souris(Minecraft mc, double x, double y) {
        ObfuscationReflectionHelper.setPrivateValue(MouseHandler.class, mc.mouseHandler, x * mc.getWindow().getScreenWidth(), "f_91507_");
        ObfuscationReflectionHelper.setPrivateValue(MouseHandler.class, mc.mouseHandler, y * mc.getWindow().getScreenHeight(), "f_91508_");
    }
}
