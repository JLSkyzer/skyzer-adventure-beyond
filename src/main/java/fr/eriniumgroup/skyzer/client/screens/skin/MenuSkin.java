package fr.eriniumgroup.skyzer.client.screens.skin;

import com.mojang.blaze3d.systems.RenderSystem;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.client.screens.pause.SkyzerPauseScreen;
import fr.eriniumgroup.skyzer.screens.ScreensClientConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.OptionsSubScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.client.event.ScreenEvent;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.IntStream;

/**
 * L'habillage des menus de Minecraft : options, touches, packs, langue, mondes, serveurs, messages… Rien n'est remplacé : les
 * écrans, leurs réglages et les ajouts des autres mods restent ceux d'origine, seul leur dessin change. Les fonds de terre, les
 * boutons, les curseurs, les onglets et les cases sont reconnus à leur texture au moment où le jeu les dessine
 * ({@code GuiGraphicsMixin}), donc un bouton ajouté par un autre mod suit aussi.
 *
 * <p>L'habillage n'est actif que pendant le rendu d'un écran concerné : ni l'inventaire, ni le HUD, ni l'écran vidéo
 * d'Embeddium ne changent.
 */
public final class MenuSkin {

    public static final ResourceLocation SCENE = SkyzerBeyond.id("textures/gui/menu/scene.png");
    /** La police du titre, une par échelle d'interface : tracée au pixel près, ses traits fins ne se perdent pas. */
    private static final ResourceLocation[] TITLE_FONTS = IntStream.rangeClosed(1, 6)
            .mapToObj(scale -> SkyzerBeyond.id("title_" + scale)).toArray(ResourceLocation[]::new);
    private static final ResourceLocation SLIDER = new ResourceLocation("textures/gui/slider.png");
    private static final ResourceLocation TABS = new ResourceLocation("textures/gui/tab_button.png");
    private static final ResourceLocation CHECKBOX = new ResourceLocation("textures/gui/checkbox.png");
    private static final ResourceLocation LIGHT_DIRT = new ResourceLocation("textures/gui/light_dirt_background.png");
    private static final ResourceLocation HEADER = new ResourceLocation("textures/gui/header_separator.png");
    private static final ResourceLocation FOOTER = new ResourceLocation("textures/gui/footer_separator.png");

    public static final int NIGHT = 0xFF0B0F1A;
    public static final int BORDER = 0xFF2C3850;
    public static final int DAWN = 0xFFFF7A45;
    public static final int TITLE = 0xFFFFC9A8;
    private static final int BODY = 0xE6131A2A;
    private static final int BODY_HOVER = 0xF0212C44;
    private static final int BODY_OFF = 0x990D1320;
    private static final float SCENE_RATIO = 16f / 9f;

    private static final Map<Class<?>, Boolean> SCOPE = new ConcurrentHashMap<>();
    private static Screen current;

    private MenuSkin() {}

    // ---------------------------------------------------------------- portée

    public static void begin(ScreenEvent.Render.Pre e) {
        current = ScreensClientConfig.get(ScreensClientConfig.ENABLED) && ScreensClientConfig.get(ScreensClientConfig.MENUS_ENABLED)
                && SCOPE.computeIfAbsent(e.getScreen().getClass(), MenuSkin::inScope) ? e.getScreen() : null;
    }

    public static void end(ScreenEvent.Render.Post e) {
        current = null;
    }

    public static boolean active() {
        return current != null;
    }

    /** Les écrans de Minecraft et de Forge, et ceux qui en héritent ; jamais un inventaire, un livre ou un panneau à écrire. */
    static boolean inScope(Class<?> screen) {
        // le menu Échap du mod est une page, mais les boutons des autres mods y restent dessinés par le jeu
        if (OptionsSubScreen.class.isAssignableFrom(screen) || screen == SkyzerPauseScreen.class) {
            return true;
        }
        for (Class<?> c = screen; c != null && c != Screen.class; c = c.getSuperclass()) {
            String name = c.getName();
            if (name.startsWith("net.minecraft.client.gui.screens.inventory.")) {
                return false;
            }
            if (name.startsWith("net.minecraft.client.gui.screens.") || name.startsWith("net.minecraftforge.client.gui.")
                    || name.startsWith("com.mojang.realmsclient.")) {
                return true;
            }
        }
        return false;
    }

    // ---------------------------------------------------------------- textures reconnues

    /** Bouton, curseur ou onglet : {@code v} est la ligne de la texture, donc l'état. Faux : le jeu dessine. */
    public static boolean sliced(GuiGraphics g, ResourceLocation texture, int x, int y, int w, int h, int v) {
        if (texture.equals(AbstractWidget.WIDGETS_LOCATION) && (v == 46 || v == 66 || v == 86)) {
            box(g, x, y, w, h, v == 86 ? BODY_HOVER : v == 66 ? BODY : BODY_OFF, v == 86 ? DAWN : BORDER, v == 86);
            return true;
        }
        if (texture.equals(SLIDER)) {
            if (v < 40) {
                box(g, x, y, w, h, 0xE60D1320, v == 20 ? DAWN : BORDER, false);
            } else {
                g.fill(x + 1, y + 1, x + w - 1, y + h - 1, v == 60 ? 0xFFFF9468 : 0xFFC75E35);
                g.fill(x + w / 2 - 1, y + 5, x + w / 2 + 1, y + h - 5, 0xB00B0F1A);
            }
            return true;
        }
        if (texture.equals(TABS)) {
            boolean selected = v < 48, hover = v == 24 || v == 72;
            g.fill(x, y, x + w, y + h, selected ? 0xD0172036 : hover ? 0xB0172036 : 0x900B0F1A);
            g.fill(x, y + h - (selected ? 2 : 1), x + w, y + h, selected || hover ? DAWN : BORDER);
            return true;
        }
        return false;
    }

    /** Fond ou case dessinés d'un bloc. {@code minU, minV} : coin de la texture. Faux : le jeu dessine. */
    public static boolean plain(GuiGraphics g, ResourceLocation texture, int x1, int x2, int y1, int y2, float minU, float minV,
                                SceneBlit scene) {
        if (texture.equals(CHECKBOX)) {
            box(g, x1, y1, x2 - x1, y2 - y1, 0xE60D1320, minU > 0 ? DAWN : BORDER, false);
            if (minV > 0) {
                diamond(g, (x1 + x2) / 2, (y1 + y2) / 2, 5, DAWN);
            }
            return true;
        }
        if (texture.equals(HEADER) || texture.equals(FOOTER)) {
            g.fill(x1, y1, x2, y1 + 1, BORDER);
            return true;
        }
        boolean light = texture.equals(LIGHT_DIRT);
        if (!light && !texture.equals(Screen.BACKGROUND_LOCATION)) {
            return false;
        }
        Minecraft mc = Minecraft.getInstance();
        float shade = light ? 0.125f : RenderSystem.getShaderColor()[0];
        boolean whole = x1 <= 0 && y1 <= 0 && x2 >= current.width && y2 >= current.height;
        boolean list = shade < 0.2f;
        if (mc.level != null && !whole) {
            g.setColor(1, 1, 1, 1);
            g.fill(x1, y1, x2, y2, list ? 0x80060911 : 0xB00B0F1A); // en jeu : le monde reste visible derrière
            return true;
        }
        background(g, x1, x2, y1, y2, list ? 0.5f : 1f, scene);
        return true;
    }

    /** La portion de la scène qui tombe sous ce rectangle : elle reste continue d'un morceau de l'écran à l'autre. */
    private static void background(GuiGraphics g, int x1, int x2, int y1, int y2, float light, SceneBlit scene) {
        float w = Math.max(1, current.width), h = Math.max(1, current.height), ratio = w / h;
        float spanU = Math.min(1, ratio / SCENE_RATIO), spanV = Math.min(1, SCENE_RATIO / ratio);
        float u0 = (1 - spanU) / 2, v0 = (1 - spanV) / 2;
        float[] before = RenderSystem.getShaderColor().clone();
        g.setColor(light, light, light, 1);
        scene.draw(SCENE, x1, x2, y1, y2, u0 + spanU * x1 / w, u0 + spanU * x2 / w, v0 + spanV * y1 / h, v0 + spanV * y2 / h);
        g.setColor(before[0], before[1], before[2], before[3]);
    }

    /** La scène entière, qui couvre l'écran : le fond d'attente de l'accueil. */
    public static void scene(GuiGraphics g, int width, int height) {
        int w = Math.max(width, Math.round(height * SCENE_RATIO)), h = Math.max(height, Math.round(w / SCENE_RATIO));
        g.blit(SCENE, (width - w) / 2, (height - h) / 2, 0, 0, w, h, w, h);
    }

    @FunctionalInterface
    public interface SceneBlit {
        void draw(ResourceLocation texture, int x1, int x2, int y1, int y2, float u1, float u2, float v1, float v2);
    }

    // ---------------------------------------------------------------- titre

    public static boolean isTitle(Component text) {
        return current != null && text == current.getTitle() && !text.getString().isEmpty();
    }

    /** Même texte que le titre : pour les écrans qui le recopient dans un composant. */
    public static boolean sameAsTitle(Component text) {
        return current != null && text.equals(current.getTitle()) && !text.getString().isEmpty();
    }

    /** Le titre de l'écran, dans la police du mod, posé sur un filet à losange. */
    public static void title(GuiGraphics g, Component text, int centre, int y) {
        var font = Minecraft.getInstance().font;
        int scale = Math.max(1, (int) Minecraft.getInstance().getWindow().getGuiScale());
        Component styled = Component.literal(text.getString())
                .withStyle(Style.EMPTY.withFont(TITLE_FONTS[Math.min(scale, TITLE_FONTS.length) - 1]));
        int w = font.width(styled), top = Math.max(0, y - 5);
        g.drawString(font, styled, centre - w / 2, top, TITLE, false);
        // un second passage un pixel plus bas épaissit les traits horizontaux, très fins dans cette police
        g.pose().pushPose();
        g.pose().translate(0, 1f / scale, 0);
        g.drawString(font, styled, centre - w / 2, top, TITLE & 0xFFFFFF | 0xA0000000, false);
        g.pose().popPose();
        int half = Math.max(24, w / 2 + 6), line = top + 13;
        g.fill(centre - half, line, centre - 4, line + 1, 0x80FF7A45);
        g.fill(centre + 5, line, centre + half + 1, line + 1, 0x80FF7A45);
        diamond(g, centre, line, 2, DAWN);
    }

    // ---------------------------------------------------------------- formes

    /** Cadre plein ; {@code lit} : les deux losanges d'angle de l'identité du mod. */
    public static void box(GuiGraphics g, int x, int y, int w, int h, int body, int border, boolean lit) {
        g.fill(x, y, x + w, y + h, body);
        g.renderOutline(x, y, w, h, border);
        if (lit) {
            diamond(g, x, y, 2, DAWN);
            diamond(g, x + w - 1, y + h - 1, 2, DAWN);
        }
    }

    public static void diamond(GuiGraphics g, int cx, int cy, int r, int color) {
        for (int dy = -r; dy <= r; dy++) {
            int half = r - Math.abs(dy);
            g.fill(cx - half, cy + dy, cx + half + 1, cy + dy + 1, color);
        }
    }
}
