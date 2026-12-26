package fr.eriniumgroup.skyzer.essentials.nick;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import fr.eriniumgroup.skyzer.core.permission.Perms;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.essentials.EssentialsPermissions;
import fr.eriniumgroup.skyzer.essentials.player.PlayerRecords;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.server.level.ServerPlayer;

/** {@code /nick <pseudo> | off | <pseudo> <joueur>}. */
public final class NickCommand {

    private NickCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("nick").requires(Perms.command("nick", true))
                .then(Commands.argument("nickname", StringArgumentType.word())
                        .executes(c -> apply(c, c.getSource().getPlayerOrException()))
                        .then(Commands.argument("player", EntityArgument.player()).executes(c -> {
                            ServerPlayer self = c.getSource().getPlayerOrException();
                            if (!Perms.get(self, EssentialsPermissions.NICK_OTHERS)) {
                                c.getSource().sendFailure(Texts.tr("essentials.nick.no_others"));
                                return 0;
                            }
                            return apply(c, EntityArgument.getPlayer(c, "player"));
                        }))));
    }

    private static int apply(CommandContext<CommandSourceStack> c, ServerPlayer target) throws CommandSyntaxException {
        String raw = StringArgumentType.getString(c, "nickname");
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
        if (other.isPresent() && !other.get().id().equals(target.getUUID())) {
            c.getSource().sendFailure(Texts.tr("essentials.nick.taken"));
            return 0;
        }
        svc.set(target.getUUID(), raw);
        refresh(target);
        c.getSource().sendSuccess(() -> Texts.tr("essentials.nick.set", r.plain()), false);
        return 1;
    }

    private static void refresh(ServerPlayer p) {
        p.refreshDisplayName();
        p.refreshTabListName();
    }
}
