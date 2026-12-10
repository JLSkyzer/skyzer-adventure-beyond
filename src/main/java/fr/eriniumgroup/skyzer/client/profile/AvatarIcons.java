package fr.eriniumgroup.skyzer.client.profile;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.ResourceLocation;

import java.io.IOException;
import java.util.UUID;

/** Tête (visage et coiffe) d'un joueur en PNG, lue dans sa texture de peau. Fil de rendu seulement. */
public final class AvatarIcons {

    private static final int SIZE = 64;

    private AvatarIcons() {}

    /** Null si la texture n'est pas lisible : la page reçoit alors une image transparente. */
    public static byte[] png(UUID uuid) {
        Minecraft mc = Minecraft.getInstance();
        PlayerInfo info = mc.getConnection() == null ? null : mc.getConnection().getPlayerInfo(uuid);
        ResourceLocation skin = info != null ? info.getSkinLocation() : DefaultPlayerSkin.getDefaultSkin(uuid);
        RenderSystem.bindTexture(mc.getTextureManager().getTexture(skin).getId());
        int width = com.mojang.blaze3d.platform.GlStateManager._getTexLevelParameter(3553, 0, 4096);
        int height = com.mojang.blaze3d.platform.GlStateManager._getTexLevelParameter(3553, 0, 4097);
        if (width < 64 || height < 32) {
            return null;
        }
        try (NativeImage texture = new NativeImage(width, height, false);
             NativeImage head = new NativeImage(SIZE, SIZE, true)) {
            texture.downloadTexture(0, false);
            int unit = width / 64;
            for (int y = 0; y < SIZE; y++) {
                for (int x = 0; x < SIZE; x++) {
                    int u = x * 8 / SIZE;
                    int v = y * 8 / SIZE;
                    int color = texture.getPixelRGBA((8 + u) * unit, (8 + v) * unit) | 0xFF000000;
                    int hat = texture.getPixelRGBA((40 + u) * unit, (8 + v) * unit);
                    if ((hat >>> 24) > 127) {
                        color = hat | 0xFF000000;
                    }
                    head.setPixelRGBA(x, y, color);
                }
            }
            return head.asByteArray();
        } catch (IOException e) {
            return null;
        }
    }
}
