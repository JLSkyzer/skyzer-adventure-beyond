package fr.eriniumgroup.skyzer.codex;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import fr.eriniumgroup.skyzer.codex.daily.DailyConfig;
import fr.eriniumgroup.skyzer.codex.loot.CodexLootConfig;
import fr.eriniumgroup.skyzer.core.command.SkzRoot;
import fr.eriniumgroup.skyzer.core.permission.Perms;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.economy.reward.ItemDelivery;
import fr.eriniumgroup.skyzer.mail.MailKind;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/** Commandes staff {@code /skz codex give|reset|reload}. */
public final class CodexCommands {

    private static final SuggestionProvider<CommandSourceStack> COLLECTIONS =
            (c, b) -> SharedSuggestionProvider.suggest(CodexCollections.all().keySet(), b);

    private CodexCommands() {}

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(SkzRoot.literal().then(Commands.literal("codex")
                .then(Commands.literal("give").requires(Perms.command("skz.codex.give", false))
                        .then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.argument("collection", StringArgumentType.word()).suggests(COLLECTIONS)
                                        .executes(c -> give(c, -1))
                                        .then(Commands.argument("index", IntegerArgumentType.integer(0, 63))
                                                .executes(c -> give(c, IntegerArgumentType.getInteger(c, "index")))))))
                .then(Commands.literal("reset").requires(Perms.command("skz.codex.reset", false))
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(c -> reset(c, null))
                                .then(Commands.argument("collection", StringArgumentType.word()).suggests(COLLECTIONS)
                                        .executes(c -> reset(c, StringArgumentType.getString(c, "collection"))))))
                .then(Commands.literal("reload").requires(Perms.command("skz.codex.reload", false))
                        .executes(CodexCommands::reload))));
    }

    private static int give(CommandContext<CommandSourceStack> c, int index) throws CommandSyntaxException {
        CommandSourceStack source = c.getSource();
        if (!CodexConfig.enabled()) {
            source.sendFailure(Texts.tr("codex.disabled"));
            return 0;
        }
        ServerPlayer target = EntityArgument.getPlayer(c, "player");
        String id = StringArgumentType.getString(c, "collection");
        CodexCollection collection = CodexCollections.get(id).orElse(null);
        if (collection == null || index >= collection.fragments().size()) {
            source.sendFailure(Texts.tr("codex.command.unknown", id));
            return 0;
        }
        int n = index >= 0 ? index
                : CodexService.get(target.server).pickIndex(target.getUUID(), collection, target.getRandom());
        ItemDelivery.giveOrMail(target, List.of(CodexItems.fragment(id, n)), MailKind.REWARD,
                Texts.tr("economy.reward.mail_subject"), "codex:give");
        source.sendSuccess(() -> Texts.tr("codex.command.given", target.getGameProfile().getName(), id, n), true);
        return 1;
    }

    private static int reset(CommandContext<CommandSourceStack> c, @Nullable String collection)
            throws CommandSyntaxException {
        CommandSourceStack source = c.getSource();
        if (!CodexConfig.enabled()) {
            source.sendFailure(Texts.tr("codex.disabled"));
            return 0;
        }
        ServerPlayer target = EntityArgument.getPlayer(c, "player");
        CodexService.get(target.server).reset(target.getUUID(), collection);
        source.sendSuccess(() -> Texts.tr("codex.command.reset", target.getGameProfile().getName()), true);
        return 1;
    }

    private static int reload(CommandContext<CommandSourceStack> c) {
        CodexCollections.Report report = CodexCollections.reload();
        List<String> errors = new ArrayList<>(report.errors());
        errors.addAll(CodexLootConfig.reload());
        errors.addAll(DailyConfig.reload(c.getSource().getServer()));
        CodexNetwork.catalogAll(c.getSource().getServer());
        int count = errors.size();
        c.getSource().sendSuccess(() -> Texts.tr("codex.command.reloaded", report.loaded(), count), true);
        errors.stream().limit(10).forEach(e -> c.getSource().sendFailure(Component.literal(e)));
        return errors.isEmpty() ? 1 : 0;
    }
}
