package fr.eriniumgroup.skyzer.exchange.trade;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import fr.eriniumgroup.skyzer.core.permission.Perms;
import fr.eriniumgroup.skyzer.core.text.Texts;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.server.level.ServerPlayer;

import java.util.Locale;

/** {@code /trade <joueur>}, {@code /trade accept|deny <joueur>}. Un joueur nommé accept ou deny ne peut pas être visé. */
public final class TradeCommands {

    private TradeCommands() {}

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("trade").requires(Perms.command("trade", true))
                .then(Commands.literal("accept").then(Commands.argument("player", EntityArgument.player())
                        .executes(c -> answer(c, true))))
                .then(Commands.literal("deny").then(Commands.argument("player", EntityArgument.player())
                        .executes(c -> answer(c, false))))
                .then(Commands.argument("player", EntityArgument.player()).executes(c -> {
                    request(c.getSource().getPlayerOrException(), EntityArgument.getPlayer(c, "player"));
                    return 1;
                })));
    }

    static void request(ServerPlayer from, ServerPlayer to) {
        TradeService.RequestResult r = TradeService.get(from.server).request(from, to);
        from.sendSystemMessage(r == TradeService.RequestResult.SENT
                ? Texts.tr("exchange.trade.sent", to.getGameProfile().getName())
                : Texts.tr("exchange.trade.refused." + r.name().toLowerCase(Locale.ROOT)));
    }

    private static int answer(CommandContext<CommandSourceStack> c, boolean accept) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        ServerPlayer from = EntityArgument.getPlayer(c, "player");
        TradeService s = TradeService.get(p.server);
        if (accept ? s.accept(p, from) : s.deny(p, from)) {
            return 1;
        }
        p.sendSystemMessage(Texts.tr("exchange.trade.no_request"));
        return 0;
    }
}
