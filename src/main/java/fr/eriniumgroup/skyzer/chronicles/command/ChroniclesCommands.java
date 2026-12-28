package fr.eriniumgroup.skyzer.chronicles.command;

import com.mojang.authlib.GameProfile;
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
import fr.eriniumgroup.skyzer.chronicles.model.Quest;
import fr.eriniumgroup.skyzer.chronicles.progress.QuestProgress;
import fr.eriniumgroup.skyzer.chronicles.progress.QuestStatus;
import fr.eriniumgroup.skyzer.core.command.SkzRoot;
import fr.eriniumgroup.skyzer.core.permission.Perms;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.essentials.player.PlayerLookup;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import javax.annotation.Nullable;

/** {@code /skz chronicles book|editor|reload|info|complete|force|reset|setact}, un nœud par sous-commande. */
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
                .then(Commands.literal("info").requires(Perms.command("skz.chronicles.info", false))
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(ChroniclesCommands::info)
                                .then(quest().executes(ChroniclesCommands::infoQuest))))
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

    /** Sélecteur ou pseudo ; un joueur absent se retrouve par sa fiche. */
    private static GameProfile target(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        try {
            return EntityArgument.getPlayer(c, "player").getGameProfile();
        } catch (CommandSyntaxException e) {
            String typed = c.getNodes().stream().filter(n -> n.getNode().getName().equals("player")).findFirst()
                    .map(n -> n.getRange().get(c.getInput())).orElse("");
            Optional<GameProfile> known = PlayerLookup.resolve(c.getSource().getServer(), typed);
            if (known.isEmpty()) {
                throw e;
            }
            return known.get();
        }
    }

    private static Component title(CommandContext<CommandSourceStack> c, Quest q) {
        ServerPlayer p = c.getSource().getPlayer();
        return q.title().toComponent(p == null ? "en_us" : ChroniclesService.lang(p));
    }

    private static MutableComponent counters(Quest q, @Nullable QuestProgress progress) {
        return Component.literal(IntStream.range(0, q.objectives().size()).mapToObj(i -> {
            long max = q.objectives().get(i).required();
            return (progress == null ? 0 : Math.min(max, progress.counter(i))) + "/" + max;
        }).collect(Collectors.joining(", ")));
    }

    private static int info(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        GameProfile p = target(c);
        if (disabled(c)) {
            return 0;
        }
        ChroniclesService service = ChroniclesService.get(c.getSource().getServer());
        UUID id = p.getId(), team = service.teamOf(id);
        var quests = ChronicleRepository.get().definitions().quests().values();
        List<Quest> running = quests.stream().filter(q -> service.status(id, q.id()) == QuestStatus.IN_PROGRESS).toList();
        long done = quests.stream().filter(q -> service.completions(team, q.id()) > 0).count();
        say(c, Texts.tr("chronicles.cmd.info", p.getName(), service.currentAct(id), done, quests.size(), running.size(),
                service.unclaimedCount(id)));
        running.stream().limit(10).forEach(q -> say(c, Component.literal(" • ").append(title(c, q)).append(" (" + q.id() + ") ")
                .append(counters(q, service.progress(id, q.id())))));
        return 1;
    }

    private static int infoQuest(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        GameProfile p = target(c);
        String quest = StringArgumentType.getString(c, "quest");
        if (disabled(c) || unknownQuest(c, quest)) {
            return 0;
        }
        ChroniclesService service = ChroniclesService.get(c.getSource().getServer());
        Quest q = ChronicleRepository.get().definitions().quests().get(quest);
        QuestStatus status = service.status(p.getId(), quest);
        say(c, Component.empty().append(title(c, q)).append(", " + p.getName() + " : ")
                .append(status == QuestStatus.HIDDEN ? Texts.tr("chronicles.cmd.info.hidden")
                        : Texts.tr("chronicles.ui." + status.name().toLowerCase(Locale.ROOT)))
                .append(", ").append(counters(q, service.progress(p.getId(), quest))));
        if (service.claimable(p.getId(), quest)) {
            say(c, Texts.tr("chronicles.cmd.info.unclaimed"));
        }
        for (String d : q.dependencies().quests()) {
            if (service.completions(service.teamOf(p.getId()), d) <= 0) {
                say(c, Texts.tr("chronicles.cmd.info.missing", d));
            }
        }
        return 1;
    }

    private static void say(CommandContext<CommandSourceStack> c, Component message) {
        c.getSource().sendSuccess(() -> message, false);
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
        GameProfile p = target(c);
        String quest = StringArgumentType.getString(c, "quest");
        if (disabled(c) || unknownQuest(c, quest)) {
            return 0;
        }
        if (!ChroniclesService.get(c.getSource().getServer()).forceComplete(p.getId(), quest)) {
            c.getSource().sendFailure(Texts.tr("chronicles.cmd.force_failed", quest));
            return 0;
        }
        success(c, Texts.tr("chronicles.cmd.forced", quest, p.getName()));
        return 1;
    }

    private static int reset(CommandContext<CommandSourceStack> c, String quest) throws CommandSyntaxException {
        GameProfile p = target(c);
        if (disabled(c)) {
            return 0;
        }
        ChroniclesService.get(c.getSource().getServer()).reset(p.getId(), quest);
        success(c, quest == null ? Texts.tr("chronicles.cmd.reset_all", p.getName())
                : Texts.tr("chronicles.cmd.reset", quest, p.getName()));
        return 1;
    }

    private static int setAct(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        GameProfile p = target(c);
        int act = IntegerArgumentType.getInteger(c, "act");
        if (disabled(c)) {
            return 0;
        }
        ChroniclesService.get(c.getSource().getServer()).setActOverride(p.getId(), act);
        success(c, act == 0 ? Texts.tr("chronicles.cmd.setact_cleared", p.getName())
                : Texts.tr("chronicles.cmd.setact", p.getName(), act));
        return 1;
    }
}
