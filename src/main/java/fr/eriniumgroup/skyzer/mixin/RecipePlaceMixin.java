package fr.eriniumgroup.skyzer.mixin;

import fr.eriniumgroup.skyzer.actionlog.capture.ContainerTracker;
import net.minecraft.recipebook.ServerPlaceRecipe;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.crafting.Recipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Journal des actions : le livre de recettes remplit un four sans clic de case. */
@Mixin(ServerPlaceRecipe.class)
public abstract class RecipePlaceMixin {

    @Inject(method = "recipeClicked", at = @At("HEAD"))
    private void skyzer$avantRecette(ServerPlayer player, Recipe<?> recipe, boolean all, CallbackInfo ci) {
        ContainerTracker.beforeGesture(player.containerMenu, player);
    }

    @Inject(method = "recipeClicked", at = @At("RETURN"))
    private void skyzer$apresRecette(ServerPlayer player, Recipe<?> recipe, boolean all, CallbackInfo ci) {
        ContainerTracker.afterGesture(player.containerMenu, player);
    }
}
