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
                       Function<Minecraft, String> values, boolean mortVoulue) {

    public static FilmStep of(String legend, Consumer<Minecraft> action) {
        return new FilmStep(legend, action, mc -> true, 1500, mc -> "", false);
    }

    public FilmStep until(Predicate<Minecraft> ready) {
        return new FilmStep(legend, action, ready, holdMs, values, mortVoulue);
    }

    public FilmStep hold(int ms) {
        return new FilmStep(legend, action, ready, ms, values, mortVoulue);
    }

    public FilmStep show(Function<Minecraft, String> values) {
        return new FilmStep(legend, action, ready, holdMs, values, mortVoulue);
    }

    /** Cette étape veut le joueur mort : ailleurs, un écran de mort fait échouer le film. */
    public FilmStep mortel() {
        return new FilmStep(legend, action, ready, holdMs, values, true);
    }
}
