package fr.eriniumgroup.skyzer.codex.daily;

import fr.eriniumgroup.skyzer.codex.CodexContent;
import fr.eriniumgroup.skyzer.protection.OwnedBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import software.bernie.geckolib.animatable.GeoBlockEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.function.BooleanSupplier;

/** Animations : {@code idle}, {@code ready} (récompense disponible pour le joueur qui regarde), {@code claim}. */
public final class AutelRecompensesBlockEntity extends OwnedBlockEntity implements GeoBlockEntity {

    public static final String CONTROLLER = "main";
    public static final String CLAIM = "claim";

    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation READY = RawAnimation.begin().thenLoop("ready");
    private static final RawAnimation CLAIMING = RawAnimation.begin().thenPlay(CLAIM);

    /** Posé par le client ; l'état « prêt » est propre à chaque joueur. */
    private static volatile BooleanSupplier ready = () -> false;

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    public AutelRecompensesBlockEntity(BlockPos pos, BlockState state) {
        super(CodexContent.AUTEL_BE.get(), pos, state);
    }

    public static void setReadySupplier(BooleanSupplier supplier) {
        ready = supplier;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, CONTROLLER, 5,
                state -> state.setAndContinue(ready.getAsBoolean() ? READY : IDLE))
                .triggerableAnim(CLAIM, CLAIMING));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
