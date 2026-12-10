package fr.eriniumgroup.skyzer.space.suit;

import earth.terrarium.adastra.common.items.armor.SpaceSuitItem;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.space.Space;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Rappelle sur les combinaisons d'Ad Astra que leur oxygène interne ne sert plus. */
@Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID)
public final class SuitTooltip {

    private SuitTooltip() {}

    @SubscribeEvent
    public static void tooltip(ItemTooltipEvent e) {
        if (Space.clientActive && e.getItemStack().getItem() instanceof SpaceSuitItem
                && !(e.getItemStack().getItem() instanceof FusionSuitItem)) {
            e.getToolTip().add(Component.translatable("skyzer_beyond.space.tooltip.internal_oxygen_unused")
                    .withStyle(ChatFormatting.GOLD));
        }
    }
}
