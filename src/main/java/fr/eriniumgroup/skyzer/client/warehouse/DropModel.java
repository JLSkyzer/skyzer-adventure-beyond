package fr.eriniumgroup.skyzer.client.warehouse;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.warehouse.rack.DropItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.extensions.common.IClientFluidTypeExtensions;
import net.minecraftforge.client.model.BakedModelWrapper;
import net.minecraftforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Dessine une goutte comme un bloc de verre plein de son fluide : le modèle du jeu, avec la texture du fluide. */
public final class DropModel extends BakedModelWrapper<BakedModel> {

    private static final int ICON = 16;

    private final Map<ResourceLocation, BakedModel> filled = new HashMap<>();
    private final ItemOverrides overrides = new ItemOverrides() {
        @Override
        public BakedModel resolve(BakedModel model, ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity who, int seed) {
            ResourceLocation still = texture(stack);
            return still == null ? originalModel : filled.computeIfAbsent(still, k -> new Filled(originalModel, sprite(k)));
        }
    };

    private DropModel(BakedModel bare) {
        super(bare);
    }

    static void wrap(ModelEvent.ModifyBakingResult e) {
        e.getModels().computeIfPresent(new ModelResourceLocation(SkyzerBeyond.id("warehouse_drop"), "inventory"), (k, m) -> new DropModel(m));
    }

    static int tint(ItemStack stack, int layer) {
        FluidStack f = DropItem.fluid(stack, 1000);
        return f.isEmpty() ? -1 : IClientFluidTypeExtensions.of(f.getFluid()).getTintColor(f);
    }

    @Nullable
    private static ResourceLocation texture(ItemStack stack) {
        FluidStack f = DropItem.fluid(stack, 1000);
        return f.isEmpty() ? null : IClientFluidTypeExtensions.of(f.getFluid()).getStillTexture(f);
    }

    private static TextureAtlasSprite sprite(ResourceLocation id) {
        return Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(id);
    }

    @Override
    public ItemOverrides getOverrides() {
        return overrides;
    }

    /** Le modèle de base, dont chaque face change de texture. */
    private static final class Filled extends BakedModelWrapper<BakedModel> {

        private static final int STRIDE = 8, U = 4;

        private final TextureAtlasSprite to;
        private final Map<Object, List<BakedQuad>> quads = new HashMap<>();

        Filled(BakedModel bare, TextureAtlasSprite to) {
            super(bare);
            this.to = to;
        }

        @Override
        public synchronized List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random) {
            return quads.computeIfAbsent(side == null ? "" : side, k -> originalModel.getQuads(state, side, random).stream().map(this::moved).toList());
        }

        private BakedQuad moved(BakedQuad q) {
            int[] v = q.getVertices().clone();
            TextureAtlasSprite from = q.getSprite();
            for (int i = 0; i < 4; i++) {
                int at = i * STRIDE + U;
                v[at] = Float.floatToRawIntBits(to.getU(from.getUOffset(Float.intBitsToFloat(v[at]))));
                v[at + 1] = Float.floatToRawIntBits(to.getV(from.getVOffset(Float.intBitsToFloat(v[at + 1]))));
            }
            return new BakedQuad(v, q.getTintIndex(), q.getDirection(), to, q.isShade());
        }

        @Override
        public List<BakedModel> getRenderPasses(ItemStack stack, boolean fabulous) {
            return List.of(this);
        }
    }

    /** Icône pour les pages : la texture du fluide, à sa couleur, taillée en goutte. {@code null} : laisser le modèle parler. */
    @Nullable
    public static byte[] icon(ItemStack stack) {
        ResourceLocation still = texture(stack);
        if (still == null) {
            return null;
        }
        var png = Minecraft.getInstance().getResourceManager().getResource(new ResourceLocation(still.getNamespace(), "textures/" + still.getPath() + ".png"));
        if (png.isEmpty()) {
            return null;
        }
        try (var in = png.get().open(); var out = new ByteArrayOutputStream()) {
            BufferedImage from = ImageIO.read(in), to = new BufferedImage(ICON, ICON, BufferedImage.TYPE_INT_ARGB);
            int tint = tint(stack, 0), w = from.getWidth(); // une texture animée empile ses images carrées
            for (int y = 0; y < ICON; y++) {
                for (int x = 0; x < ICON; x++) {
                    if (inDrop(x + 0.5, y + 0.5)) {
                        int c = from.getRGB(x * w / ICON, y * w / ICON), rgb = 0;
                        for (int s = 0; s < 24; s += 8) {
                            int light = inDrop(x - 0.5, y - 0.5) ? 0 : 40;
                            rgb |= Math.min(255, (c >> s & 255) * (tint >> s & 255) / 255 + light) << s;
                        }
                        to.setRGB(x, y, 0xFF000000 | rgb);
                    }
                }
            }
            ImageIO.write(to, "png", out);
            return out.toByteArray();
        } catch (IOException e) {
            return null;
        }
    }

    /** Un rond en bas, une pointe en haut. */
    private static boolean inDrop(double x, double y) {
        double dx = Math.abs(x - 8), dy = y - 10;
        return dx * dx + dy * dy <= 25 || y > 1 && y < 10 && dx < 4.6 * Math.pow((y - 1) / 8, 0.8);
    }
}
