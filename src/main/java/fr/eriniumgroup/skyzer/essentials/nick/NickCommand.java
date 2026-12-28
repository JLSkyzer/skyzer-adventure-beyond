package fr.eriniumgroup.skyzer.essentials.nick;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import fr.eriniumgroup.skyzer.core.permission.Perms;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.essentials.EssentialsPermissions;
import fr.eriniumgroup.skyzer.essentials.player.PlayerRecords;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/** {@code /nick <pseudo> | off | <pseudo> <joueur>} et {@code /realname <surnom>}. */
public final class NickCommand {

    private NickCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("nick").requires(Perms.command("nick", true))
                // tout le reste de la ligne : un argument d'un seul mot refuse le « & » des couleurs
                .then(Commands.argument("nickname", StringArgumentType.greedyString()).suggests(NickCommand::suggest).executes(NickCommand::run)));
        d.register(Commands.literal("realname").requires(Perms.command("realname", false))
                .then(Commands.argument("nickname", StringArgumentType.word()).executes(NickCommand::realName)));
    }

    /** Le second mot est un joueur. */
    private static CompletableFuture<Suggestions> suggest(CommandContext<CommandSourceStack> c, SuggestionsBuilder b) {
        int space = b.getRemaining().lastIndexOf(' ');
        return space < 0 ? b.buildFuture() : SharedSuggestionProvider.suggest(c.getSource().getOnlinePlayerNames(), b.createOffset(b.getStart() + space + 1));
    }

    private static int run(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        String[] words = StringArgumentType.getString(c, "nickname").strip().split(" +");
        ServerPlayer self = c.getSource().getPlayerOrException();
        if (words.length == 1) {
            return apply(c, self, words[0]);
        }
        if (!Perms.get(self, EssentialsPermissions.NICK_OTHERS)) {
            c.getSource().sendFailure(Texts.tr("essentials.nick.no_others"));
            return 0;
        }
        ServerPlayer target = words.length == 2 ? self.server.getPlayerList().getPlayerByName(words[1]) : null;
        if (target == null) {
            c.getSource().sendFailure(Texts.tr("essentials.util.unknown", words[1]));
            return 0;
        }
        return apply(c, target, words[0]);
    }

    /** Le vrai pseudo derrière un surnom. */
    private static int realName(CommandContext<CommandSourceStack> c) {
        String nick = StringArgumentType.getString(c, "nickname");
        var server = c.getSource().getServer();
        List<String> names = NickService.get(server).holders(nick).stream()
                .map(id -> PlayerRecords.get(server).byId(id).map(r -> r.name()).orElse(id.toString())).toList();
        if (names.isEmpty()) {
            c.getSource().sendFailure(Texts.tr("essentials.nick.nobody", nick));
            return 0;
        }
        c.getSource().sendSuccess(() -> Texts.tr("essentials.nick.real", nick, String.join(", ", names)), false);
        return names.size();
    }

    private static int apply(CommandContext<CommandSourceStack> c, ServerPlayer target, String raw) {
        NickService svc = NickService.get(target.server);
        if (raw.equalsIgnoreCase("off")) {
            svc.clear(target.getUUID());
            refresh(target);
            c.getSource().sendSuccess(() -> Texts.tr("essentials.nick.cleared"), false);
            return 1;
        }
        NickFormat.Result r = NickFormat.parse(raw, Perms.get(target, EssentialsPermissions.NICK_COLOR), Perms.get(target, EssentialsPermissions.NICK_FORMAT));
        if (r.errorKey() != null) {
            c.getSource().sendFailure(Texts.tr("essentials.nick.invalid_msg"));
            return 0;
        }
        var other = PlayerRecords.get(target.server).byName(r.plain());
        if (other.isPresent() && !other.get().id().equals(target.getUUID()) || svc.holders(r.plain()).stream().anyMatch(id -> !id.equals(target.getUUID()))) {
            c.getSource().sendFailure(Texts.tr("essentials.nick.taken"));
            return 0;
        }
        svc.set(target.getUUID(), raw);
        refresh(target);
        c.getSource().sendSuccess(() -> Texts.tr("essentials.nick.set", r.plain()), false);
        return 1;
    }

    static void refresh(ServerPlayer p) {
        p.refreshDisplayName();
        p.refreshTabListName();
    }
}
