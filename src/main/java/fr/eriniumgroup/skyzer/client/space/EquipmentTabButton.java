package fr.eriniumgroup.skyzer.client.space;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.space.Space;
import fr.eriniumgroup.skyzer.space.SpaceNetwork;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Onglet de l'inventaire qui ouvre l'Équipement spatial ; absent tant que l'espace est coupé. */
@Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID, value = Dist.CLIENT)
public final class EquipmentTabButton extends Button {

    private static final ResourceLocation ICON = SkyzerBeyond.id("textures/gui/space_tab.png");

    private final InventoryScreen screen;

    private EquipmentTabButton(InventoryScreen screen) {
        super(0, 0, 20, 20, Component.translatable("skyzer_beyond.space.equipment.title"),
                b -> SpaceNetwork.REGISTRAR.sendToServer(new SpaceNetwork.C2SOpenEquipment()), DEFAULT_NARRATION);
        this.screen = screen;
        setTooltip(Tooltip.create(getMessage()));
        follow();
    }

    /** Le livre de recettes déplace l'inventaire : le bouton le suit. */
    private void follow() {
        setX(screen.getGuiLeft() + 152);
        setY(screen.getGuiTop() - 20);
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        follow();
        g.fill(getX(), getY(), getX() + width, getY() + height, isHoveredOrFocused() ? 0xFF3EE6C4 : 0xFF263042);
        g.fill(getX() + 1, getY() + 1, getX() + width - 1, getY() + height - 1, 0xFF0B0F1A);
        g.blit(ICON, getX() + 2, getY() + 2, 0, 0, 16, 16, 16, 16);
    }

    @SubscribeEvent
    public static void init(ScreenEvent.Init.Post e) {
        if (Space.clientActive && e.getScreen() instanceof InventoryScreen inventory) {
            e.addListener(new EquipmentTabButton(inventory));
        }
    }
}
