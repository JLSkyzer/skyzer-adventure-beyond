package fr.eriniumgroup.skyzer.client.compat.jei;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.client.screens.inventory.InventoryRail;
import fr.eriniumgroup.skyzer.client.fusion.FusionClientRecipes;
import fr.eriniumgroup.skyzer.fusion.FusionContent;
import fr.eriniumgroup.skyzer.web.SideAreaScreen;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.gui.handlers.IGuiContainerHandler;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.registration.IRecipeTransferRegistration;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * JEI s'écarte du panneau latéral des écrans hybrides (Borne…) au lieu de le recouvrir, et montre les recettes de
 * Fusion. Chargé seulement si JEI est présent.
 */
@JeiPlugin
public final class SkyzerJeiPlugin implements IModPlugin {

    @Override
    public ResourceLocation getPluginUid() {
        return new ResourceLocation(SkyzerBeyond.MOD_ID, "jei");
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        registration.addRecipeCategories(new FusionRecipeCategory(registration.getJeiHelpers().getGuiHelper()));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        registration.addRecipes(FusionRecipeCategory.TYPE, FusionClientRecipes.all());
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalyst(new ItemStack(FusionContent.CORE.get()), FusionRecipeCategory.TYPE);
    }

    @Override
    public void registerRecipeTransferHandlers(IRecipeTransferRegistration registration) {
        registration.addRecipeTransferHandler(new CardTransfer.Station(), mezz.jei.api.constants.RecipeTypes.CRAFTING);
        registration.addUniversalRecipeTransferHandler(new CardTransfer.Automation(registration.getJeiHelpers(), registration.getTransferHelper()));
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime runtime) {
        CardTransfer.Automation.runtime = runtime;
    }

    @Override
    public void onRuntimeUnavailable() {
        CardTransfer.Automation.runtime = null;
    }

    @Override
    @SuppressWarnings({"rawtypes", "unchecked"})
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        registration.addGuiContainerHandler((Class) net.minecraft.client.gui.screens.inventory.AbstractContainerScreen.class, new IGuiContainerHandler<AbstractContainerScreen<?>>() {
            @Override
            public List<Rect2i> getGuiExtraAreas(AbstractContainerScreen<?> screen) {
                int[] a = screen instanceof SideAreaScreen h ? h.sideArea() : null;
                Rect2i rail = a == null ? InventoryRail.area(screen) : new Rect2i(a[0], a[1], a[2], a[3]);
                return rail == null ? List.of() : List.of(rail);
            }
        });
    }
}
