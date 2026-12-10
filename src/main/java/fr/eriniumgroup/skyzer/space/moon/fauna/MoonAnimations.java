package fr.eriniumgroup.skyzer.space.moon.fauna;

import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;

/** Contrôleur commun : repos ou marche. */
final class MoonAnimations {

    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("walk");

    private MoonAnimations() {}

    static <T extends GeoEntity> void register(AnimatableManager.ControllerRegistrar controllers, T entity) {
        controllers.add(new AnimationController<>(entity, "move", 4,
                state -> state.setAndContinue(state.isMoving() ? WALK : IDLE)));
    }
}
