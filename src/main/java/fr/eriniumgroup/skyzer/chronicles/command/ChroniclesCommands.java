package fr.eriniumgroup.skyzer.chronicles.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import fr.eriniumgroup.skyzer.chronicles.ChronicleRepository;
import fr.eriniumgroup.skyzer.chronicles.ChroniclesConfig;
import fr.eriniumgroup.skyzer.chronicles.ChroniclesService;
import fr.eriniumgroup.skyzer.chronicles.LoadReport;
import fr.eriniumgroup.skyzer.chronicles.book.BookActions;
import fr.eriniumgroup.skyzer.chronicles.editor.EditorActions;
import fr.eriniumgroup.skyzer.core.command.SkzRoot;
import fr.eriniumgroup.skyzer.core.permission.Perms;
import fr.eriniumgroup.skyzer.core.text.Texts;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** {@code /skz chronicles book|editor|reload|complete|force|reset|setact}, un nœud par sous-commande. */
public final class ChroniclesCommands {

    private ChroniclesCommands() {}

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(SkzRoot.literal().then(Commands.literal("chronicles")
                .then(Commands.literal("book").requires(Perms.command("skz.chronicles.book", true))
                        .executes(ChroniclesCommands::book))
                .then(Commands.literal("editor").requires(Perms.command("skz.chronicles.editor", false))
                        .executes(ChroniclesCommands::editor))
                .then(Commands.literal("reload").requires(Perms.command("skz.chronicles.reload", false))
                        .executes(ChroniclesCommands::reload))
                .then(Commands.literal("complete").requires(Perms.command("skz.chronicles.complete", false))
                        .then(Commands.argument("players", EntityArgument.players())
                                .then(quest().executes(c -> complete(c, null))
                                        .then(Commands.argument("objective", StringArgumentType.word())
                                                .executes(c -> complete(c, StringArgumentType.getString(c, "objective")))))))
                .then(Commands.literal("force").requires(Perms.command("skz.chronicles.force", false))
                        .then(Commands.argument("player", EntityArgument.player())
                                .then(quest().executes(ChroniclesCommands::force))))
                .then(Commands.literal("reset").requires(Perms.command("skz.chronicles.reset", false))
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(c -> reset(c, null))
                                .then(quest().executes(c -> reset(c, StringArgumentType.getString(c, "quest"))))))
                .then(Commands.literal("setact").requires(Perms.command("skz.chronicles.setact", false))
                        .then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.argument("act", IntegerArgumentType.integer(0, 3))
                                        .executes(ChroniclesCommands::setAct))))));
    }

    private static RequiredArgumentBuilder<CommandSourceStack, String> quest() {
        return Commands.argument("quest", StringArgumentType.word()).suggests((c, b) ->
                SharedSuggestionProvider.suggest(ChronicleRepository.get().definitions().quests().keySet(), b));
    }

    private static boolean disabled(CommandContext<CommandSourceStack> c) {
        if (ChroniclesConfig.enabled()) {
            return false;
        }
        c.getSource().sendFailure(Texts.tr("chronicles.disabled"));
        return true;
    }

    private static boolean unknownQuest(CommandContext<CommandSourceStack> c, String quest) {
        if (ChronicleRepository.get().definitions().quests().containsKey(quest)) {
            return false;
        }
        c.getSource().sendFailure(Texts.tr("chronicles.cmd.unknown_quest", quest));
        return true;
    }

    private static void success(CommandContext<CommandSourceStack> c, Component message) {
        c.getSource().sendSuccess(() -> message, true);
    }

    private static int book(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        if (disabled(c)) {
            return 0;
        }
        return BookActions.openBook(p) ? 1 : 0;
    }

    private static int editor(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        if (disabled(c)) {
            return 0;
        }
        if (!EditorActions.open(p)) {
            c.getSource().sendFailure(Texts.tr("chronicles.cmd.editor_denied"));
            return 0;
        }
        return 1;
    }

    private static int reload(CommandContext<CommandSourceStack> c) {
        LoadReport r = ChronicleRepository.get().reload();
        EditorActions.definitionsChanged(c.getSource().getServer());
        success(c, Texts.tr("chronicles.cmd.reloaded", r.groups(), r.chapters(), r.quests(), r.rewardTables(),
                r.errors().size(), r.warnings().size()));
        r.errors().stream().limit(10).forEach(e -> c.getSource().sendFailure(Component.literal(e)));
        r.warnings().stream().limit(10).forEach(w -> success(c, Component.literal(w)));
        return r.quests();
    }

    private static int complete(CommandContext<CommandSourceStack> c, String objective) throws CommandSyntaxException {
        var players = EntityArgument.getPlayers(c, "players");
        String quest = StringArgumentType.getString(c, "quest");
        if (disabled(c) || unknownQuest(c, quest)) {
            return 0;
        }
        ChroniclesService service = ChroniclesService.get(c.getSource().getServer());
        int n = 0;
        for (ServerPlayer p : players) {
            if (service.completeCommandObjective(p, quest, objective)) {
                n++;
            }
        }
        if (n == 0) {
            c.getSource().sendFailure(Texts.tr("chronicles.cmd.complete_none", quest));
            return 0;
        }
        success(c, Texts.tr("chronicles.cmd.complete", quest, n));
        return n;
    }

    private static int force(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = EntityArgument.getPlayer(c, "player");
        String quest = StringArgumentType.getString(c, "quest");
        if (disabled(c) || unknownQuest(c, quest)) {
            return 0;
        }
        if (!ChroniclesService.get(c.getSource().getServer()).forceComplete(p.getUUID(), quest)) {
            c.getSource().sendFailure(Texts.tr("chronicles.cmd.force_failed", quest));
            return 0;
        }
        success(c, Texts.tr("chronicles.cmd.forced", quest, p.getGameProfile().getName()));
        return 1;
    }

    private static int reset(CommandContext<CommandSourceStack> c, String quest) throws CommandSyntaxException {
        ServerPlayer p = EntityArgument.getPlayer(c, "player");
        if (disabled(c)) {
            return 0;
        }
        ChroniclesService.get(c.getSource().getServer()).reset(p.getUUID(), quest);
        success(c, quest == null ? Texts.tr("chronicles.cmd.reset_all", p.getGameProfile().getName())
                : Texts.tr("chronicles.cmd.reset", quest, p.getGameProfile().getName()));
        return 1;
    }

    private static int setAct(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = EntityArgument.getPlayer(c, "player");
        int act = IntegerArgumentType.getInteger(c, "act");
        if (disabled(c)) {
            return 0;
        }
        ChroniclesService.get(c.getSource().getServer()).setActOverride(p.getUUID(), act);
        success(c, act == 0 ? Texts.tr("chronicles.cmd.setact_cleared", p.getGameProfile().getName())
                : Texts.tr("chronicles.cmd.setact", p.getGameProfile().getName(), act));
        return 1;
    }
}
