package fr.eriniumgroup.skyzer.client.space;

import earth.terrarium.adastra.client.renderers.entities.vehicles.RocketRenderer;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

import java.util.function.Consumer;

/** Extensions d'objets côté client, hors des classes communes. */
public final class SpaceItemExtensions {

    public static final ResourceLocation ROCKET_TEXTURE = SkyzerBeyond.id("textures/entity/rocket/tier_5_rocket.png");

    private SpaceItemExtensions() {}

    public static void rocket(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(new IClientItemExtensions() {
            private BlockEntityWithoutLevelRenderer renderer;

            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (renderer == null) {
                    renderer = new RocketRenderer.ItemRenderer(SkyzerRocketModel.LAYER, ROCKET_TEXTURE);
                }
                return renderer;
            }
        });
    }
}
