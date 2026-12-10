package fr.eriniumgroup.skyzer.client.space;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

import java.util.function.Consumer;

/** Extensions d'objets côté client, hors des classes communes. */
public final class SpaceItemExtensions {

    private SpaceItemExtensions() {}

    /** La fusée tenue en main ou posée au sol (l'inventaire montre son icône, voir le modèle d'objet). */
    public static void rocket(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(new IClientItemExtensions() {
            private BlockEntityWithoutLevelRenderer renderer;

            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (renderer == null) {
                    renderer = new RocketItemRenderer();
                }
                return renderer;
            }
        });
    }

    private static final class RocketItemRenderer extends BlockEntityWithoutLevelRenderer {

        private RocketItemRenderer() {
            super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
        }

        @Override
        public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack pose, MultiBufferSource buffers,
                                 int light, int overlay) {
            GeoMesh.ROCKET.draw(pose, buffers, RenderType.entityCutoutNoCull(GeoMesh.ROCKET.texture()), light, b -> true);
            GeoMesh.ROCKET.glow(pose, buffers, b -> true);
        }
    }
}
