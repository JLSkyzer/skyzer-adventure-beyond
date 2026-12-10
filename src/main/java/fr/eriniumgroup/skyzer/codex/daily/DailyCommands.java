package fr.eriniumgroup.skyzer.codex.daily;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import fr.eriniumgroup.skyzer.codex.CodexConfig;
import fr.eriniumgroup.skyzer.core.command.SkzRoot;
import fr.eriniumgroup.skyzer.core.permission.Perms;
import fr.eriniumgroup.skyzer.core.text.Texts;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.server.level.ServerPlayer;

/** {@code /daily}, {@code /daily claim} et {@code /skz daily setlast}. */
public final class DailyCommands {

    private DailyCommands() {}

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("daily").requires(Perms.command("daily", true))
                .executes(DailyCommands::open)
                .then(Commands.literal("claim").executes(DailyCommands::claim)));
        d.register(SkzRoot.literal().then(Commands.literal("daily")
                .then(Commands.literal("setlast").requires(Perms.command("skz.daily.setlast", false))
                        .then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.argument("days", IntegerArgumentType.integer(0, 3650))
                                        .executes(DailyCommands::setLast))))));
    }

    private static int open(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        // une commande n'ouvre rien par-dessus un menu ouvert (un échange serait annulé)
        if (p.containerMenu != p.inventoryMenu) {
            return 0;
        }
        DailyScreen.open(p, null);
        return 1;
    }

    private static int claim(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        DailyService.DailyResult result = DailyService.get(p.server).claim(p);
        DailyScreen.report(p, result);
        if (result == DailyService.DailyResult.OK) {
            DailyScreen.refresh(p);
        }
        return result == DailyService.DailyResult.OK ? 1 : 0;
    }

    private static int setLast(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        if (!CodexConfig.dailyEnabled()) {
            c.getSource().sendFailure(Texts.tr("daily.disabled"));
            return 0;
        }
        ServerPlayer target = EntityArgument.getPlayer(c, "player");
        int days = IntegerArgumentType.getInteger(c, "days");
        DailyService.get(target.server).setLastClaimDaysAgo(target.getUUID(), days);
        DailyService.get(target.server).sendStatus(target, false);
        c.getSource().sendSuccess(() -> Texts.tr("daily.command.setlast", target.getGameProfile().getName(), days), true);
        return 1;
    }
}
