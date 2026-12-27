package fr.eriniumgroup.skyzer.client.warehouse;

import fr.eriniumgroup.skyzer.warehouse.WarehouseContent;
import fr.eriniumgroup.skyzer.warehouse.net.FacadeBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.client.ChunkRenderTypeSet;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.event.RegisterColorHandlersEvent;
import net.minecraftforge.client.model.IDynamicBakedModel;
import net.minecraftforge.client.model.data.ModelData;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Dessine une façade avec le modèle du bloc qu'elle imite. */
record FacadeModel(BakedModel bare) implements IDynamicBakedModel {

    static void wrap(ModelEvent.ModifyBakingResult e) {
        for (BlockState s : WarehouseContent.FACADE.get().getStateDefinition().getPossibleStates()) {
            e.getModels().computeIfPresent(BlockModelShaper.stateToModelLocation(s), (k, m) -> new FacadeModel(m));
        }
    }

    /** Herbe, feuillages : la teinte du bloc imité, à cet endroit. */
    static void tint(RegisterColorHandlersEvent.Block e) {
        e.register((state, level, pos, index) -> level != null && pos != null && level.getBlockEntity(pos) instanceof FacadeBlockEntity be && be.look() != null
                ? e.getBlockColors().getColor(be.look(), level, pos, index) : -1, WarehouseContent.FACADE.get());
    }

    private static BakedModel of(BlockState look) {
        return Minecraft.getInstance().getBlockRenderer().getBlockModel(look);
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource rand, ModelData data, @Nullable RenderType type) {
        BlockState look = data.get(FacadeBlockEntity.LOOK);
        return look == null ? bare.getQuads(state, side, rand, data, type) : of(look).getQuads(look, side, rand, ModelData.EMPTY, type);
    }

    @Override
    public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource rand, ModelData data) {
        BlockState look = data.get(FacadeBlockEntity.LOOK);
        return look == null ? bare.getRenderTypes(state, rand, data) : of(look).getRenderTypes(look, rand, ModelData.EMPTY);
    }

    @Override
    public TextureAtlasSprite getParticleIcon(ModelData data) {
        BlockState look = data.get(FacadeBlockEntity.LOOK);
        return look == null ? bare.getParticleIcon(data) : of(look).getParticleIcon(ModelData.EMPTY);
    }

    @Override
    public boolean useAmbientOcclusion() {
        return true;
    }

    @Override
    public boolean isGui3d() {
        return true;
    }

    @Override
    public boolean usesBlockLight() {
        return true;
    }

    @Override
    public boolean isCustomRenderer() {
        return false;
    }

    @Override
    @SuppressWarnings("deprecation")
    public TextureAtlasSprite getParticleIcon() {
        return bare.getParticleIcon();
    }

    @Override
    public ItemOverrides getOverrides() {
        return ItemOverrides.EMPTY;
    }
}
