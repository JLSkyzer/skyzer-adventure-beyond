package fr.eriniumgroup.skyzer.client.web;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexSorting;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.joml.Matrix4f;

import javax.annotation.Nullable;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Icônes d'objets servies aux pages par {@code mod://skyzer_beyond/icon/<ns>/<chemin>[?nbt=<hash>]} : PNG 64×64 dessinés depuis
 * les modèles du jeu et des mods ({@link ItemRaster}), avec un cache.
 */
@Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ItemIcons {

    private static final Logger LOG = LogManager.getLogger("skyzer-web");
    private static final int SIZE = 64;

    private static final Map<String, ItemStack> STACKS = new LinkedHashMap<>(256, 0.75f, false) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, ItemStack> eldest) {
            return size() > 4_096;
        }
    };
    private static final Map<String, byte[]> PNGS = new LinkedHashMap<>(128, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, byte[]> eldest) {
            return size() > 1_024;
        }
    };

    private ItemIcons() {}

    /** 16 premiers caractères hexadécimaux minuscules du SHA-256 de {@code snbt} en UTF-8. */
    public static String nbtHash(String snbt) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-256").digest(snbt.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < 8; i++) {
                sb.append(String.format("%02x", d[i]));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    public static String iconUrl(String id, @Nullable String hash) {
        int colon = id.indexOf(':');
        String ns = colon < 0 ? "minecraft" : id.substring(0, colon);
        String path = colon < 0 ? id : id.substring(colon + 1);
        return WebPages.BASE + "icon/" + ns + "/" + path + (hash == null ? "" : "?nbt=" + hash);
    }

    /** Mémorise la pile pour que la page puisse en demander l'icône ; rend l'adresse de l'icône. */
    public static synchronized String register(ItemStack stack) {
        var key = ForgeRegistries.ITEMS.getKey(stack.getItem());
        String id = key == null ? "minecraft:barrier" : key.toString();
        if (!stack.hasTag()) {
            return iconUrl(id, null);
        }
        String hash = nbtHash(stack.getTag().toString());
        STACKS.put(hash, stack.copyWithCount(1));
        return iconUrl(id, hash);
    }

    /** L'objet que montre cette adresse, avec ses données ; vide si elle n'en désigne aucun. */
    public static synchronized ItemStack stack(String url) {
        if (!(WebPages.route(url).orElse(null) instanceof WebPages.Icon icon)) {
            return ItemStack.EMPTY;
        }
        ItemStack known = icon.nbtHash() == null ? null : STACKS.get(icon.nbtHash());
        Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(icon.namespace(), icon.path()));
        return known != null ? known : item == null ? ItemStack.EMPTY : new ItemStack(item);
    }

    /** PNG de l'icône ; à appeler sur le fil de rendu seulement. */
    public static synchronized byte[] png(WebPages.Icon icon) {
        String key = icon.namespace() + ":" + icon.path() + "#" + (icon.nbtHash() == null ? "" : icon.nbtHash());
        byte[] cached = PNGS.get(key);
        if (cached != null) {
            return cached;
        }
        byte[] out = WebAvatars.BLANK;
        try {
            Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(icon.namespace(), icon.path()));
            ItemStack stack = icon.nbtHash() != null ? STACKS.get(icon.nbtHash()) : null;
            if (stack == null && item != null) {
                stack = new ItemStack(item);
            }
            if (stack != null && !stack.isEmpty()) {
                byte[] drop = stack.getItem() instanceof fr.eriniumgroup.skyzer.warehouse.rack.DropItem ? fr.eriniumgroup.skyzer.client.warehouse.DropModel.icon(stack) : null;
                out = drop != null ? drop : drawn(stack);
            }
        } catch (RuntimeException | IOException e) {
            LOG.warn("[web] icon {} not rendered", key, e);
        }
        LOG.debug("[web] icon {}: {} bytes", key, out.length);
        if (System.getProperty("skyzer.iconDebug") != null) {
            try {
                java.nio.file.Files.write(java.nio.file.Path.of("icon-debug-" + key.replaceAll("[^a-z0-9]", "_") + ".png"), out);
            } catch (IOException ignored) {
            }
        }
        PNGS.put(key, out);
        return out;
    }

    /** Dessiné par le calcul ; à défaut, la texture à plat de l'objet, sinon le moteur du jeu. */
    private static byte[] drawn(ItemStack stack) throws IOException {
        try {
            byte[] solid = ItemRaster.png(stack);
            if (solid != null) {
                return solid;
            }
        } catch (RuntimeException e) { // le modèle d'un autre mod
            LOG.warn("[web] model of {} not drawn", stack, e);
        }
        byte[] flat = flatTexture(stack.getItem());
        return flat != null ? flat : render(stack);
    }

    /**
     * Texture à plat de l'objet, lue dans ses modèles JSON (parents suivis) : fiable là où le rendu hors écran rend 0 pixel.
     * Rend {@code null} si aucune texture simple n'est trouvée.
     */
    @Nullable
    static byte[] flatTexture(Item item) {
        var key = ForgeRegistries.ITEMS.getKey(item);
        if (key == null) {
            return null;
        }
        var rm = Minecraft.getInstance().getResourceManager();
        java.util.Map<String, String> textures = new java.util.HashMap<>();
        String model = key.getNamespace() + ":item/" + key.getPath();
        for (int depth = 0; depth < 6 && model != null; depth++) {
            ResourceLocation loc = new ResourceLocation(model);
            var res = rm.getResource(new ResourceLocation(loc.getNamespace(), "models/" + loc.getPath() + ".json"));
            if (res.isEmpty()) {
                break;
            }
            try (var in = res.get().open(); var rd = new java.io.InputStreamReader(in, StandardCharsets.UTF_8)) {
                var json = net.minecraft.util.GsonHelper.parse(rd);
                if (json.has("textures")) {
                    for (var e : json.getAsJsonObject("textures").entrySet()) {
                        textures.putIfAbsent(e.getKey(), e.getValue().getAsString());
                    }
                }
                model = json.has("parent") ? json.get("parent").getAsString() : null;
            } catch (IOException | RuntimeException e) {
                return null;
            }
        }
        for (String k : new String[]{"layer0", "all", "front", "top", "side", "particle"}) {
            String t = textures.get(k);
            for (int i = 0; t != null && t.startsWith("#") && i < 4; i++) {
                t = textures.get(t.substring(1));
            }
            if (t == null || t.startsWith("#")) {
                continue;
            }
            ResourceLocation tl = new ResourceLocation(t);
            var png = rm.getResource(new ResourceLocation(tl.getNamespace(), "textures/" + tl.getPath() + ".png"));
            if (png.isPresent()) {
                try (var in = png.get().open()) {
                    return in.readAllBytes();
                } catch (IOException e) {
                    return null;
                }
            }
        }
        return null;
    }

    private static byte[] render(ItemStack stack) throws IOException {
        Minecraft mc = Minecraft.getInstance();
        RenderTarget target = new TextureTarget(SIZE, SIZE, true, Minecraft.ON_OSX);
        try {
            target.bindWrite(true);
            target.setClearColor(0f, 0f, 0f, 0f);
            target.clear(Minecraft.ON_OSX);
            RenderSystem.enableDepthTest();
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
            RenderSystem.backupProjectionMatrix();
            RenderSystem.setProjectionMatrix(new Matrix4f().setOrtho(0, 16, 16, 0, 1000, 3000), VertexSorting.ORTHOGRAPHIC_Z);
            var pose = RenderSystem.getModelViewStack();
            pose.pushPose();
            pose.setIdentity();
            pose.translate(0, 0, -2000);
            RenderSystem.applyModelViewMatrix();
            GuiGraphics g = new GuiGraphics(mc, mc.renderBuffers().bufferSource());
            g.renderItem(stack, 0, 0);
            g.flush();
            com.mojang.blaze3d.platform.GlStateManager._getError();
            try (NativeImage image = new NativeImage(SIZE, SIZE, false)) {
                RenderSystem.bindTexture(target.getColorTextureId());
                image.downloadTexture(0, false);
                image.flipY();
                int opaque = 0;
                for (int yy = 0; yy < SIZE; yy++) {
                    for (int xx = 0; xx < SIZE; xx++) {
                        if ((image.getPixelRGBA(xx, yy) >>> 24) != 0) {
                            opaque++;
                        }
                    }
                }
                if (opaque == 0) {
                    LOG.warn("[web] icon of {} is empty", ForgeRegistries.ITEMS.getKey(stack.getItem()));
                }
                return image.asByteArray();
            } finally {
                pose.popPose();
                RenderSystem.applyModelViewMatrix();
                RenderSystem.restoreProjectionMatrix();
            }
        } finally {
            mc.getMainRenderTarget().bindWrite(true);
            target.destroyBuffers();
        }
    }

    /** Les icônes dépendent des modèles : vidées à chaque rechargement des ressources. */
    @SubscribeEvent
    public static void onReload(RegisterClientReloadListenersEvent e) {
        e.registerReloadListener((net.minecraft.server.packs.resources.ResourceManagerReloadListener) rm -> {
            synchronized (ItemIcons.class) {
                PNGS.clear();
            }
        });
    }
}
