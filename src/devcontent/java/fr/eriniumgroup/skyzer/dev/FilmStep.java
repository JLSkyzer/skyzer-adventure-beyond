package fr.eriniumgroup.skyzer.dev;

import net.minecraft.client.Minecraft;

import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Une étape d'un film : une action jouée une fois, une condition « prêt », un temps de pause pour qu'on voie le
 * résultat, et un texte de valeurs lues en direct (affiché dans le bandeau).
 */
public record FilmStep(String legend, Consumer<Minecraft> action, Predicate<Minecraft> ready, int holdMs,
                       Function<Minecraft, String> values) {

    public static FilmStep of(String legend, Consumer<Minecraft> action) {
        return new FilmStep(legend, action, mc -> true, 1500, mc -> "");
    }

    public FilmStep until(Predicate<Minecraft> ready) {
        return new FilmStep(legend, action, ready, holdMs, values);
    }

    public FilmStep hold(int ms) {
        return new FilmStep(legend, action, ready, ms, values);
    }

    public FilmStep show(Function<Minecraft, String> values) {
        return new FilmStep(legend, action, ready, holdMs, values);
    }
}
