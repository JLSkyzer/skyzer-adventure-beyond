package fr.eriniumgroup.skyzer.client.compat.jei;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.web.SideAreaScreen;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.gui.handlers.IGuiContainerHandler;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/** JEI s'écarte du panneau latéral des écrans hybrides (Borne…) au lieu de le recouvrir. Chargé seulement si JEI est présent. */
@JeiPlugin
public final class SkyzerJeiPlugin implements IModPlugin {

    @Override
    public ResourceLocation getPluginUid() {
        return new ResourceLocation(SkyzerBeyond.MOD_ID, "jei");
    }

    @Override
    @SuppressWarnings({"rawtypes", "unchecked"})
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        registration.addGuiContainerHandler((Class) net.minecraft.client.gui.screens.inventory.AbstractContainerScreen.class, new IGuiContainerHandler<AbstractContainerScreen<?>>() {
            @Override
            public List<Rect2i> getGuiExtraAreas(AbstractContainerScreen<?> screen) {
                int[] a = screen instanceof SideAreaScreen h ? h.sideArea() : null;
                return a == null ? List.of() : List.of(new Rect2i(a[0], a[1], a[2], a[3]));
            }
        });
    }
}
