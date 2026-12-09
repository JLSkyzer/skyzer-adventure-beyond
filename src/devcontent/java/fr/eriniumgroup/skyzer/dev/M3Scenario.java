package fr.eriniumgroup.skyzer.dev;

import net.minecraft.client.Minecraft;

import java.util.ArrayList;
import java.util.List;

import static fr.eriniumgroup.skyzer.dev.FilmActions.*;

/** M3 — commandes essentials : homes limités, téléportation avec délai, warps, kits, corbeille, utilitaires. */
final class M3Scenario implements FilmScenario {

    @Override
    public String id() {
        return "m3";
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

    @Override
    public List<FilmStep> steps() {
        List<FilmStep> s = new ArrayList<>();
        s.add(etape("Connexion au monde", mc -> {}).until(M3Scenario::enJeu).hold(2500));
        s.add(etape("/sethome atelier", mc -> cmd(mc, "sethome atelier")).hold(1800));
        s.add(etape("/sethome mine", mc -> cmd(mc, "sethome mine")).hold(1800));
        s.add(etape("/sethome tour", mc -> cmd(mc, "sethome tour")).hold(1800));
        s.add(etape("Un quatrième home : refusé, la limite est de 3", mc -> cmd(mc, "sethome refuge")).hold(2500));
        s.add(etape("/homes : la liste cliquable", mc -> cmd(mc, "homes")).hold(2500));
        s.add(etape("On s'éloigne de 30 blocs", mc -> cmd(mc, "tp @s ~30 ~ ~")).hold(2000));
        s.add(etape("/home atelier : trois secondes immobile", mc -> cmd(mc, "home atelier")).hold(4500));
        s.add(etape("/setwarp marche 10", mc -> cmd(mc, "setwarp marche 10")).hold(2000));
        s.add(etape("/warps : l'écran des destinations", mc -> cmd(mc, "warps")).until(M3Scenario::ecranOuvert).hold(4000));
        s.add(etape("Échap", mc -> keyOnScreen(mc, 256)).hold(1200));
        s.add(etape("/kits : le kit de départ, déjà reçu", mc -> cmd(mc, "kits")).until(M3Scenario::ecranOuvert).hold(4000));
        s.add(etape("Échap", mc -> keyOnScreen(mc, 256)).hold(1200));
        s.add(etape("De la pierre à jeter", mc -> cmd(mc, "give @s minecraft:cobblestone 64")).hold(1500));
        s.add(etape("/trash : la corbeille", mc -> cmd(mc, "trash")).until(M3Scenario::ecranOuvert).hold(4000));
        s.add(etape("Maj+clic de la pierre vers la corbeille", mc -> quickMove(mc, "minecraft:cobblestone")).hold(3000));
        s.add(etape("Échap : tout est détruit", mc -> keyOnScreen(mc, 256)).hold(1500));
        s.add(etape("/near, /seen, /playtime", mc -> { cmd(mc, "near"); cmd(mc, "seen Dev"); cmd(mc, "playtime"); }).hold(3500));
        s.add(etape("/heal, /fly", mc -> { cmd(mc, "heal"); cmd(mc, "fly"); }).hold(2500));
        s.add(etape("Fin", mc -> {}).hold(1500));
        return s;
    }
}
