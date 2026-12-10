package fr.eriniumgroup.skyzer.earlywindow;

import java.nio.file.Path;
import java.util.function.IntConsumer;
import java.util.function.Supplier;

/** Notre fenêtre, derrière une interface : le repli sur Forge se teste sans GPU. Fil principal seulement. */
interface Backend {

    /** Ouvre la fenêtre et lance le rendu ; lève au moindre problème. */
    void start(String[] arguments, Path gameDir) throws Throwable;

    /** Échec du fil de rendu, ou {@code null}. */
    Throwable failure();

    /** Défait notre fenêtre (avant le passage au jeu). */
    void teardown();

    /** Arrête le rendu, rend la fenêtre et son contexte au fil appelant. */
    long handOff(Supplier<String> title);

    void updateFramebufferSize(IntConsumer width, IntConsumer height);

    boolean positionWindow(IntConsumer width, IntConsumer height, IntConsumer x, IntConsumer y);

    /** Événements de la fenêtre et, après le passage au jeu, une image au plus à 60 Hz. */
    void tick(boolean handedOff);

    String glVersion();

    /** La scène utilisable sur le fil du jeu, ou {@code null}. */
    SharedScene scene();
}
