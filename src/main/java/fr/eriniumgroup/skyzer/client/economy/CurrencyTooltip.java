package fr.eriniumgroup.skyzer.client.economy;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.economy.Currency;
import fr.eriniumgroup.skyzer.economy.CurrencyItem;
import fr.eriniumgroup.skyzer.economy.Money;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Locale;

/** Info-bulle : valeur unitaire et valeur de la pile. */
@Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID, value = Dist.CLIENT)
public final class CurrencyTooltip {

    private CurrencyTooltip() {}

    @SubscribeEvent
    public static void onTooltip(ItemTooltipEvent e) {
        if (e.getItemStack().getItem() instanceof CurrencyItem c) {
            String lang = Minecraft.getInstance().options.languageCode;
            Locale loc = lang != null && lang.toLowerCase(Locale.ROOT).startsWith("fr") ? Locale.FRENCH : Locale.ENGLISH;
            e.getToolTip().add(Component.translatable("skyzer_beyond.economy.tooltip.value",
                    Money.format(c.denomination().value(), loc), Money.format(Currency.valueOf(e.getItemStack()), loc)));
        }
    }
}
