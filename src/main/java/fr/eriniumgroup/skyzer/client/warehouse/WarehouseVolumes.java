package fr.eriniumgroup.skyzer.client.warehouse;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.warehouse.WarehouseClientConfig;
import fr.eriniumgroup.skyzer.warehouse.WarehouseSounds;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.client.gui.components.OptionsList;
import net.minecraft.client.gui.screens.SoundOptionsScreen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.common.ForgeConfigSpec;

/**
 * Les deux curseurs de l'Entrepôt dans Options → Musique et sons (S8.5). Ils s'ajoutent à ceux de Minecraft : le volume
 * général et « Blocs » comptent toujours. Pendant qu'on glisse, la valeur vit ici ; le fichier n'est écrit qu'à la fermeture.
 */
public final class WarehouseVolumes {

    private static final class Setting {
        private final String key;
        private Double live;

        Setting(String key) {
            this.key = key;
        }

        double get(ForgeConfigSpec.DoubleValue saved) {
            return live != null ? live : saved.get();
        }

        void save(ForgeConfigSpec.DoubleValue saved) {
            if (live != null) {
                saved.set(live);
                live = null;
            }
        }

        OptionInstance<Double> option(double now) {
            return new OptionInstance<>(key, OptionInstance.noTooltip(), (caption, v) -> Options.genericValueLabel(caption, v == 0
                    ? CommonComponents.OPTION_OFF : Component.literal((int) Math.round(v * 100) + " %")), OptionInstance.UnitDouble.INSTANCE, now, v -> live = v);
        }
    }

    private static final Setting ROBOTS = new Setting("skyzer_beyond.warehouse.option.robots");
    private static final Setting ALERTS = new Setting("skyzer_beyond.warehouse.option.alerts");

    private WarehouseVolumes() {}

    /** Part du volume laissée à ce son : 1 pour tout ce qui n'est pas à l'Entrepôt. */
    public static float of(ResourceLocation sound) {
        if (!sound.getNamespace().equals(SkyzerBeyond.MOD_ID) || !sound.getPath().startsWith(WarehouseSounds.PREFIX) || !fr.eriniumgroup.skyzer.core.config.SkyzerClientConfig.SPEC.isLoaded()) {
            return 1;
        }
        return (float) (sound.getPath().startsWith(WarehouseSounds.ALERTS) ? ALERTS.get(WarehouseClientConfig.ALERTS) : ROBOTS.get(WarehouseClientConfig.ROBOTS));
    }

    static void onInit(ScreenEvent.Init.Post e) {
        if (!(e.getScreen() instanceof SoundOptionsScreen)) {
            return;
        }
        e.getListenersList().stream().filter(OptionsList.class::isInstance).map(OptionsList.class::cast).findFirst().ifPresent(list -> {
            list.addSmall(new OptionInstance<?>[] {ROBOTS.option(ROBOTS.get(WarehouseClientConfig.ROBOTS)), ALERTS.option(ALERTS.get(WarehouseClientConfig.ALERTS))});
            list.addSmall(new OptionInstance<?>[] {OptionInstance.createBoolean("skyzer_beyond.warehouse.option.messages", WarehouseClientConfig.MESSAGES.get(),
                    v -> WarehouseClientConfig.MESSAGES.set(v))});
        });
    }

    static void onClose(ScreenEvent.Closing e) {
        if (e.getScreen() instanceof SoundOptionsScreen) {
            ROBOTS.save(WarehouseClientConfig.ROBOTS);
            ALERTS.save(WarehouseClientConfig.ALERTS);
        }
    }
}
