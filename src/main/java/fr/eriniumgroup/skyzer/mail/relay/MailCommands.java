package fr.eriniumgroup.skyzer.mail.relay;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import fr.eriniumgroup.skyzer.core.permission.Perms;
import fr.eriniumgroup.skyzer.core.text.Texts;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.server.level.ServerPlayer;

import java.util.Locale;

/** {@code /mail}, {@code /mail send <joueur> <message>} (joueur hors ligne admis). */
public final class MailCommands {

    private MailCommands() {}

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("mail").requires(Perms.command("mail", true))
                .executes(c -> {
                    MailScreens.open(c.getSource().getPlayerOrException());
                    return 1;
                })
                .then(Commands.literal("send").then(Commands.argument("player", StringArgumentType.word())
                        .suggests((c, b) -> SharedSuggestionProvider.suggest(c.getSource().getOnlinePlayerNames(), b))
                        .then(Commands.argument("message", StringArgumentType.greedyString()).executes(c -> {
                            ServerPlayer p = c.getSource().getPlayerOrException();
                            MailSend.Result r = MailSend.send(p, StringArgumentType.getString(c, "player"),
                                    StringArgumentType.getString(c, "message"));
                            p.sendSystemMessage(Texts.tr("mail.send." + r.name().toLowerCase(Locale.ROOT)));
                            return r == MailSend.Result.SENT ? 1 : 0;
                        })))));
    }
}
