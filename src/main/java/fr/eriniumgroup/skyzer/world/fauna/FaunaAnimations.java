package fr.eriniumgroup.skyzer.world.fauna;

import software.bernie.geckolib.core.animatable.GeoAnimatable;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;

import java.util.function.Function;

/** Les deux contrôleurs des créatures de M14 : posture en boucle, gestes déclenchés par le serveur. */
public final class FaunaAnimations {

    public static final String ACTION = "action";

    private FaunaAnimations() {}

    /** Boucle {@code posture} (nom d'animation choisi à chaque image) et gestes ponctuels {@code actions}. */
    public static <T extends GeoAnimatable> void register(AnimatableManager.ControllerRegistrar controllers, T animatable,
                                                         Function<Boolean, String> posture, String... actions) {
        controllers.add(new AnimationController<>(animatable, "posture", 5, state ->
                state.setAndContinue(RawAnimation.begin().thenLoop(posture.apply(state.isMoving())))));
        if (actions.length > 0) {
            AnimationController<T> action = new AnimationController<>(animatable, ACTION, 0, state -> PlayState.STOP);
            for (String name : actions) {
                action.triggerableAnim(name, RawAnimation.begin().thenPlay(name));
            }
            controllers.add(action);
        }
    }

    /** Marche ou repos. */
    public static Function<Boolean, String> walking() {
        return moving -> moving ? "walk" : "idle";
    }
}
