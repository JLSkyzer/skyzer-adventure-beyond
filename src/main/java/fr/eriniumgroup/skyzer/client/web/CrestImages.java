package fr.eriniumgroup.skyzer.client.web;

import com.mojang.blaze3d.platform.NativeImage;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.crew.Crest;
import fr.eriniumgroup.skyzer.crew.crest.CrestArt;
import fr.eriniumgroup.skyzer.crew.crest.CrestLibrary;
import fr.eriniumgroup.skyzer.crew.crest.CrestNet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/** Blasons peints à la demande : PNG pour les pages, textures pour ce que le jeu dessine lui-même. */
public final class CrestImages {

    private static final int KEPT = 256;
    private static final int TEXTURE = 64;

    private static final Map<WebPages.CrestImage, byte[]> PNG = Collections.synchronizedMap(new LinkedHashMap<>(64, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<WebPages.CrestImage, byte[]> eldest) {
            return size() > KEPT;
        }
    });
    /** Fil de rendu seulement. */
    private static final Map<Crest, ResourceLocation> TEXTURES = new HashMap<>();
    private static int next;

    private CrestImages() {}

    public static void init() {
        CrestNet.onChanged(CrestImages::clear);
    }

    /** Depuis n'importe quel fil : le navigateur demande sur les siens. */
    public static byte[] png(WebPages.CrestImage r) {
        byte[] known = PNG.get(r);
        if (known == null) {
            known = CrestArt.png(CrestLibrary.CLIENT.paint(r.crest(), r.size()), r.size());
            PNG.put(r, known);
        }
        return known;
    }

    /** Texture carrée du blason, à dessiner entière. */
    public static ResourceLocation texture(Crest crest) {
        return TEXTURES.computeIfAbsent(crest, c -> {
            int[] argb = CrestLibrary.CLIENT.paint(c, TEXTURE);
            NativeImage img = new NativeImage(TEXTURE, TEXTURE, false);
            for (int i = 0; i < argb.length; i++) {
                int p = argb[i];
                // NativeImage range les octets en ABGR
                img.setPixelRGBA(i % TEXTURE, i / TEXTURE, p & 0xFF00FF00 | (p & 0xFF) << 16 | p >> 16 & 0xFF);
            }
            DynamicTexture texture = new DynamicTexture(img);
            texture.setFilter(true, false);
            ResourceLocation id = SkyzerBeyond.id("crest/" + next++);
            Minecraft.getInstance().getTextureManager().register(id, texture);
            return id;
        });
    }

    private static void clear() {
        PNG.clear();
        TEXTURES.values().forEach(Minecraft.getInstance().getTextureManager()::release);
        TEXTURES.clear();
    }
}
