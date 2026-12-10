package fr.eriniumgroup.skyzer.codex.daily;

import fr.eriniumgroup.skyzer.codex.CodexConfig;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.core.text.Texts;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** À l'entrée (après le Sceau) : état pour l'Autel, et rappel si la récompense attend. Aucun écran n'est poussé. */
public final class DailyLoginEvents {

    private DailyLoginEvents() {}

    public static void joined(ServerPlayer p) {
        if (!Guard.realPlayer(p)) {
            return;
        }
        DailyService service = DailyService.get(p.server);
        boolean remind = CodexConfig.dailyEnabled() && CodexConfig.get(CodexConfig.DAILY_REMINDER, true)
                && service.claimable(p.getUUID());
        service.sendStatus(p, remind);
        if (remind) {
            Component button = Texts.tr("daily.reminder.button").copy().withStyle(s -> s.withColor(ChatFormatting.GOLD)
                    .withUnderlined(true).withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/daily")));
            p.sendSystemMessage(Texts.tr("daily.reminder").copy().append(" ").append(button));
        }
    }
}
