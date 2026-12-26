package fr.eriniumgroup.skyzer.contracts.profile;

import fr.eriniumgroup.skyzer.crew.CrewIndex;
import fr.eriniumgroup.skyzer.economy.Money;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;

import java.util.Locale;
import java.util.Optional;

/** « [Titre] [SIGLE] » devant le nom, dans le chat et la liste des joueurs. */
public final class NameFormatEvents {

    private NameFormatEvents() {}

    public static void displayName(PlayerEvent.NameFormat event) {
        prefix(event.getEntity()).ifPresent(p -> event.setDisplayname(p.append(event.getDisplayname())));
    }

    public static void tabName(PlayerEvent.TabListNameFormat event) {
        Optional<MutableComponent> prefix = prefix(event.getEntity());
        if (prefix.isEmpty()) {
            return;
        }
        Component current = event.getDisplayName();
        // sans nom imposé par un autre mod, le nom affiché porte déjà le titre
        event.setDisplayName(current == null ? event.getEntity().getDisplayName() : prefix.get().append(current));
    }

    private static Optional<MutableComponent> prefix(Player player) {
        if (!(player instanceof ServerPlayer p) || p instanceof FakePlayer || !p.server.isSameThread()) {
            return Optional.empty();
        }
        Optional<MutableComponent> title = title(p);
        CrewIndex.Info crew = CrewIndex.of(p.getUUID());
        if (crew == null) {
            return title;
        }
        MutableComponent tag = Component.literal("[" + crew.tag() + "] ").withStyle(s -> s.withColor(crew.color()));
        // une racine neutre : aucune couleur ne déborde sur le nom
        MutableComponent root = Component.empty();
        title.ifPresent(root::append);
        return Optional.of(root.append(tag));
    }

    private static Optional<MutableComponent> title(ServerPlayer p) {
        return TitleService.get(p.server).activeTitle(p.getUUID()).map(title -> {
            Locale locale = Money.locale(p);
            Component text = title.text().toComponent("fr".equals(locale.getLanguage()) ? "fr_fr" : "en_us");
            TextColor color = TextColor.parseColor(title.color());
            return Component.literal("[").append(text).append("] ")
                    .withStyle(color == null ? Style.EMPTY : Style.EMPTY.withColor(color));
        });
    }
}
