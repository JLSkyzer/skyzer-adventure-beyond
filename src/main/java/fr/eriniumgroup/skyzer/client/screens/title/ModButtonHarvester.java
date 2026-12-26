package fr.eriniumgroup.skyzer.client.screens.title;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.PlainTextButton;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.contents.TranslatableContents;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Les boutons que les autres mods ajoutent à l'écran titre : on laisse l'écran vanilla s'initialiser à part. */
public final class ModButtonHarvester {

    private static final int MAX = 24;
    private static final Set<String> VANILLA = Set.of("menu.singleplayer", "menu.multiplayer", "menu.online",
            "menu.options", "menu.quit", "menu.playdemo", "menu.resetdemo", "fml.menu.mods",
            "narrator.button.accessibility", "narrator.button.language", "title.credits");

    private ModButtonHarvester() {}

    public static List<AbstractButton> harvest(TitleScreen vanilla, int width, int height) {
        List<AbstractButton> out = new ArrayList<>();
        try {
            // déclenche ScreenEvent.Init : les mods y ajoutent leurs boutons
            vanilla.init(Minecraft.getInstance(), width, height);
            for (GuiEventListener child : vanilla.children()) {
                if (child instanceof AbstractButton button && !(button instanceof PlainTextButton)
                        && !isVanilla(button) && out.size() < MAX) {
                    out.add(button);
                }
            }
        } catch (RuntimeException e) {
            SkyzerBeyond.LOGGER.warn("[skyzer_beyond] could not read the other mods' buttons", e);
        }
        return out;
    }

    private static boolean isVanilla(AbstractButton button) {
        return button.getMessage().getContents() instanceof TranslatableContents t && VANILLA.contains(t.getKey());
    }
}
