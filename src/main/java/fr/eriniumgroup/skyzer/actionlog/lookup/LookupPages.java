package fr.eriniumgroup.skyzer.actionlog.lookup;

import fr.eriniumgroup.skyzer.actionlog.ActionLogConfig;
import fr.eriniumgroup.skyzer.actionlog.store.ActionLogStore;
import fr.eriniumgroup.skyzer.core.text.Texts;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Derniers résultats de chaque demandeur, affichés page par page. Fil du serveur uniquement. */
public final class LookupPages {

    private static final UUID CONSOLE = new UUID(0, 0);
    private static final Map<UUID, List<ActionLogStore.Hit>> RESULTS = new HashMap<>();

    private LookupPages() {}

    static void keep(CommandSourceStack source, List<ActionLogStore.Hit> hits) {
        RESULTS.put(key(source), hits);
    }

    static void forget(UUID player) {
        RESULTS.remove(player);
    }

    public static void clear() {
        RESULTS.clear();
    }

    /** Affiche une page (de 1 au nombre de pages) ; 0 s'il n'y a rien à afficher. */
    static int show(CommandSourceStack source, int page) {
        List<ActionLogStore.Hit> hits = RESULTS.get(key(source));
        if (hits == null || hits.isEmpty()) {
            source.sendSystemMessage(Texts.tr("actionlog.lookup.no_result").withStyle(ChatFormatting.GRAY));
            return 0;
        }
        int size = ActionLogConfig.PAGE_SIZE.get();
        int pages = (hits.size() + size - 1) / size;
        int shown = Math.max(1, Math.min(page, pages));
        MutableComponent header = Texts.tr("actionlog.page", shown, pages, hits.size()).withStyle(ChatFormatting.GOLD);
        header.append(" ").append(button("◂", shown - 1, shown > 1)).append(" ").append(button("▸", shown + 1, shown < pages));
        source.sendSystemMessage(header);
        String here = source.getEntity() instanceof ServerPlayer p ? p.level().dimension().location().toString() : "";
        long now = System.currentTimeMillis();
        for (ActionLogStore.Hit hit : hits.subList((shown - 1) * size, Math.min(shown * size, hits.size()))) {
            MutableComponent line = ResultFormatter.line(hit.record(), now);
            if (!hit.dimId().equals(here)) {
                line.append(" ").append(Component.literal("[" + hit.dimId() + "]").withStyle(ChatFormatting.DARK_GRAY));
            }
            source.sendSystemMessage(line);
        }
        return 1;
    }

    private static Component button(String glyph, int page, boolean active) {
        MutableComponent text = Component.literal("[" + glyph + "]");
        return active
                ? text.withStyle(s -> s.withColor(ChatFormatting.AQUA)
                        .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/skz lookup page " + page)))
                : text.withStyle(ChatFormatting.DARK_GRAY);
    }

    private static UUID key(CommandSourceStack source) {
        return source.getEntity() instanceof ServerPlayer p ? p.getUUID() : CONSOLE;
    }
}
