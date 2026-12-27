package fr.eriniumgroup.skyzer.dev;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

import java.util.ArrayList;
import java.util.List;

import static fr.eriniumgroup.skyzer.dev.FilmKit.faire;
import static fr.eriniumgroup.skyzer.dev.FilmKit.souple;

/** Plusieurs mondes solo neufs créés de suite, graines toutes différentes : un refus d'entrée fait échouer l'essai. */
final class WorldsScenario implements FilmScenario {

    private static final int WORLDS = 6;

    @Override
    public String id() {
        return "mondes";
    }

    @Override
    public boolean titre() {
        return true;
    }

    @Override
    public boolean login() {
        return true;
    }

    @Override
    public List<FilmStep> steps() {
        List<FilmStep> s = new ArrayList<>();
        faire(s, "Écran titre", MenusScenario::lockWindow, 3000);
        for (int i = 1; i <= WORLDS; i++) {
            String name = "essai-monde-" + i;
            faire(s, "Monde " + i, mc -> create(mc, name), 2000);
            for (int k = 0; k < 6; k++) {
                souple(s, "Création du monde " + i, WarehouseScenario::accepted, mc -> WarehouseScenario.accepted(mc) && mc.level != null && mc.player != null, 80_000, 500, FilmActions::screenName);
            }
            s.add(FilmStep.of("Entré dans le monde " + i, mc -> {}).until(mc -> mc.level != null && mc.player != null).hold(15_000));
            s.add(FilmStep.of("Toujours dans le monde " + i, mc -> {}).until(mc -> mc.level != null && mc.player != null).hold(500));
            s.add(FilmStep.of("Retour au titre", mc -> {
                mc.level.disconnect();
                mc.clearLevel(new TitleScreen());
            }).until(mc -> mc.level == null && mc.getSingleplayerServer() == null).hold(4000));
        }
        return s;
    }

    private static void create(Minecraft mc, String name) {
        LevelSettings settings = new LevelSettings(name, GameType.CREATIVE, false, Difficulty.PEACEFUL, true, new GameRules(), WorldDataConfiguration.DEFAULT);
        mc.createWorldOpenFlows().createFreshLevel(name, settings, new WorldOptions(System.nanoTime(), true, false), WorldPresets::createNormalWorldDimensions);
    }
}
