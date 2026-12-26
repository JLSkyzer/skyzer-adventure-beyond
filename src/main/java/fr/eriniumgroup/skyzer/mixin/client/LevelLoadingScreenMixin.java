package fr.eriniumgroup.skyzer.mixin.client;

import fr.eriniumgroup.skyzer.client.screens.skin.MenuSkin;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.util.FastColor;
import net.minecraft.world.level.chunk.ChunkStatus;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Chargement d'un monde : la carte des chunks va de la nuit à l'aurore au lieu du gris au blanc. */
@Mixin(LevelLoadingScreen.class)
public abstract class LevelLoadingScreenMixin {

    @Unique
    private static final int skyzer$EMPTY = 0xFF131A2A, skyzer$FULL = 0xFF3EE6C4;

    @Shadow
    @Final
    private static Object2IntMap<ChunkStatus> COLORS;

    @Inject(method = "render", at = @At("HEAD"))
    private void skyzer$colors(GuiGraphics g, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        int full = skyzer$FULL & 0xFFFFFF;
        if (!MenuSkin.active() || COLORS.getInt(ChunkStatus.FULL) == full) {
            return;
        }
        int last = ChunkStatus.FULL.getIndex();
        for (ChunkStatus status : ChunkStatus.getStatusList()) {
            COLORS.put(status, FastColor.ARGB32.lerp((float) status.getIndex() / last, skyzer$EMPTY, skyzer$FULL) & 0xFFFFFF);
        }
        COLORS.defaultReturnValue(skyzer$EMPTY & 0xFFFFFF);
    }
}
