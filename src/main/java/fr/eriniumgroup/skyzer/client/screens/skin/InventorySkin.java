package fr.eriniumgroup.skyzer.client.screens.skin;

import com.mojang.blaze3d.platform.NativeImage;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.screens.ScreensClientConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.EffectRenderingInventoryScreen;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraftforge.client.event.ScreenEvent;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * L'habillage de l'inventaire, survie et créatif. Les écrans restent ceux du jeu et des mods qui y ajoutent des boutons ou des
 * cases : seules leurs images changent, au moment où le jeu les dessine ({@code GuiGraphicsMixin}).
 *
 * <p>Les images de Minecraft ont leur dessin dans le mod (tools/inventaire.py). Celles des autres mods (Curios, armures
 * cosmétiques, onglets) sont relues chez le joueur et recolorées en mémoire : leurs gris deviennent les teintes du mod, leurs
 * icônes restent.
 */
public final class InventorySkin {

    /** Gris du texte des inventaires de Minecraft, illisible sur fond de nuit. */
    private static final int VANILLA_LABEL = 0x404040;
    private static final int LABEL = 0xFFC9A8;
    private static final int HOVER = 0x66FFB08A;

    private static final Map<String, ResourceLocation> OWN = Map.of(
            "textures/gui/container/inventory.png", own("inventory"),
            "textures/gui/container/creative_inventory/tabs.png", own("tabs"),
            "textures/gui/container/creative_inventory/tab_items.png", own("tab_items"),
            "textures/gui/container/creative_inventory/tab_item_search.png", own("tab_item_search"),
            "textures/gui/container/creative_inventory/tab_inventory.png", own("tab_inventory"));

    /** Zone à laisser telle quelle, en pixels d'une feuille de 256. */
    private record Area(int x, int y, int w, int h) {
        boolean has(int px, int py) {
            return px >= x && py >= y && px < x + w && py < y + h;
        }
    }

    private static final Map<String, List<Area>> RECOLOURED = Map.of(
            "minecraft:textures/gui/recipe_book.png", List.of(new Area(148, 38, 60, 180), new Area(0, 200, 28, 50)),
            "curios:textures/gui/inventory.png", List.of(new Area(50, 0, 41, 30)),
            "curios:textures/gui/inventory_revamp.png", List.of(new Area(32, 24, 44, 26), new Area(75, 0, 16, 8), new Area(122, 0, 42, 34)),
            "cosmeticarmorreworked:textures/gui/cosarmorinventory.png", List.of(new Area(0, 166, 256, 90)),
            "customnpcs:textures/gui/tabs.png", List.of());

    /** Gris de Minecraft → teinte du mod : filets, bords de case, case, panneau. */
    private static final int[][] RAMP = {{0x00, 0x2C3850}, {0x37, 0x29354D}, {0x55, 0x2C3850}, {0x8B, 0x090D16}, {0xC6, 0x141B2B}, {0xFF, 0x29354D}};
    private static final int TOP = 0x182032, BOTTOM = 0x0E131F;

    private static final Map<ResourceLocation, ResourceLocation> READY = new HashMap<>();
    private static boolean active;

    private InventorySkin() {}

    private static ResourceLocation own(String name) {
        return SkyzerBeyond.id("textures/gui/inventory/" + name + ".png");
    }

    // ---------------------------------------------------------------- portée

    public static boolean covers(Object screen) {
        return screen instanceof EffectRenderingInventoryScreen<?> && ScreensClientConfig.get(ScreensClientConfig.ENABLED)
                && ScreensClientConfig.get(ScreensClientConfig.INVENTORY_ENABLED);
    }

    public static void begin(ScreenEvent.Render.Pre e) {
        active = covers(e.getScreen());
    }

    public static void end(ScreenEvent.Render.Post e) {
        active = false;
    }

    public static boolean active() {
        return active;
    }

    // ---------------------------------------------------------------- dessin

    /** L'image à dessiner à la place de {@code texture} ; elle-même si rien ne la remplace. */
    public static ResourceLocation swap(ResourceLocation texture) {
        ResourceLocation known = READY.get(texture);
        if (known == null) {
            known = texture.getNamespace().equals("minecraft") ? OWN.get(texture.getPath()) : null;
            if (known == null) {
                List<Area> kept = RECOLOURED.get(texture.toString());
                known = kept == null ? texture : recolour(texture, kept);
            }
            READY.put(texture, known);
        }
        return known;
    }

    public static int label(int color) {
        return (color & 0xFFFFFF) == VANILLA_LABEL ? color & 0xFF000000 | LABEL : color;
    }

    /** Teinte de la case survolée. */
    public static int hover(int color) {
        return active && color == 0x80FFFFFF ? HOVER : color;
    }

    private static ResourceLocation recolour(ResourceLocation texture, List<Area> kept) {
        Minecraft mc = Minecraft.getInstance();
        try (InputStream in = mc.getResourceManager().open(texture)) {
            NativeImage img = NativeImage.read(in);
            int w = img.getWidth(), h = img.getHeight();
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    int u = x * 256 / w, v = y * 256 / h;
                    if (kept.stream().noneMatch(a -> a.has(u, v))) {
                        img.setPixelRGBA(x, y, shade(img.getPixelRGBA(x, y), v));
                    }
                }
            }
            ResourceLocation id = SkyzerBeyond.id("inventory_skin/" + texture.getNamespace() + "/" + texture.getPath());
            mc.getTextureManager().register(id, new DynamicTexture(img));
            return id;
        } catch (IOException | RuntimeException e) {
            SkyzerBeyond.LOGGER.warn("[Screens] inventory look: {} kept as it is", texture, e);
            return texture;
        }
    }

    /** Pixel ABGR de NativeImage ; une couleur franche n'est pas un gris d'interface et reste. */
    static int shade(int abgr, int v) {
        int r = abgr & 255, g = abgr >> 8 & 255, b = abgr >> 16 & 255;
        if (abgr >>> 24 == 0 || Math.max(r, Math.max(g, b)) - Math.min(r, Math.min(g, b)) > 14) {
            return abgr;
        }
        int grey = (r + g + b) / 3, rgb;
        if (Math.abs(grey - 0xC6) < 4) {
            rgb = mix(TOP, BOTTOM, Math.min(1, v / 166.0));
        } else {
            int i = 1;
            while (i < RAMP.length - 1 && grey > RAMP[i][0]) {
                i++;
            }
            rgb = mix(RAMP[i - 1][1], RAMP[i][1], (grey - RAMP[i - 1][0]) / (double) (RAMP[i][0] - RAMP[i - 1][0]));
        }
        return abgr & 0xFF000000 | (rgb & 255) << 16 | rgb & 0xFF00 | rgb >> 16 & 255;
    }

    private static int mix(int a, int b, double t) {
        int out = 0;
        for (int s = 16; s >= 0; s -= 8) {
            out |= (int) Math.round((a >> s & 255) + ((b >> s & 255) - (a >> s & 255)) * t) << s;
        }
        return out;
    }

    /** Un pack de ressources change : les images sont à relire. */
    public static ResourceManagerReloadListener reloader() {
        return manager -> {
            var textures = Minecraft.getInstance().getTextureManager();
            READY.values().stream().filter(t -> t.getPath().startsWith("inventory_skin/")).forEach(textures::release);
            READY.clear();
        };
    }
}
