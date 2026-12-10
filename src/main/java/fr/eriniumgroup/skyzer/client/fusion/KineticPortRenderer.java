package fr.eriniumgroup.skyzer.client.fusion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.content.kinetics.base.RotatedPillarKineticBlock;
import fr.eriniumgroup.skyzer.fusion.port.KineticPortBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.registries.ForgeRegistries;

/** Dessine l'arbre Create qui traverse le port. */
public final class KineticPortRenderer extends KineticBlockEntityRenderer<KineticPortBlockEntity> {

    private static final ResourceLocation SHAFT = new ResourceLocation("create", "shaft");

    public KineticPortRenderer(BlockEntityRendererProvider.Context context) {
        super(context);
    }

    // sans la coupure « Flywheel affiche ce bloc » : aucune visualisation Flywheel n'existe pour ce port
    @Override
    protected void renderSafe(KineticPortBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer,
                              int light, int overlay) {
        renderRotatingKineticBlock(be, getRenderedBlockState(be), ms, buffer.getBuffer(RenderType.solid()), light);
    }

    @Override
    protected BlockState getRenderedBlockState(KineticPortBlockEntity be) {
        Block shaft = ForgeRegistries.BLOCKS.getValue(SHAFT);
        if (shaft == null || shaft == Blocks.AIR) {
            return be.getBlockState();
        }
        return shaft.defaultBlockState().setValue(RotatedPillarKineticBlock.AXIS,
                be.getBlockState().getValue(RotatedPillarKineticBlock.AXIS));
    }
}
