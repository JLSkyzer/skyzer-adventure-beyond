package fr.eriniumgroup.skyzer.essentials.chat;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.core.permission.Perms;
import fr.eriniumgroup.skyzer.core.permission.StaffShield;
import fr.eriniumgroup.skyzer.essentials.inspect.FlagsData;
import fr.eriniumgroup.skyzer.essentials.inspect.InspectEvents;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.essentials.player.PlayerLookup;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.server.level.ServerPlayer;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** {@code /msg /tell /w /r /ignore}. Un message ignoré paraît envoyé à l'émetteur : rien ne révèle l'ignore. */
public final class MsgCommands {

    private static final Map<UUID, UUID> LAST = new HashMap<>();

    private MsgCommands() {}

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        LiteralArgumentBuilder<CommandSourceStack> msg = Commands.literal("msg").requires(Perms.command("msg", true))
                .then(Commands.argument("player", EntityArgument.player())
                        .then(Commands.argument("message", StringArgumentType.greedyString())
                                .executes(c -> send(c, EntityArgument.getPlayer(c, "player"), StringArgumentType.getString(c, "message")))));
        var node = d.register(msg);
        d.register(Commands.literal("tell").requires(Perms.command("tell", true)).redirect(node));
        d.register(Commands.literal("w").requires(Perms.command("w", true)).redirect(node));
        d.register(Commands.literal("r").requires(Perms.command("r", true))
                .then(Commands.argument("message", StringArgumentType.greedyString()).executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    UUID last = LAST.get(p.getUUID());
                    ServerPlayer to = last == null ? null : p.server.getPlayerList().getPlayer(last);
                    if (to == null) {
                        c.getSource().sendFailure(Texts.tr("essentials.msg.nobody"));
                        return 0;
                    }
                    return send(c, to, StringArgumentType.getString(c, "message"));
                })));
        d.register(Commands.literal("ignore").requires(Perms.command("ignore", true))
                .executes(MsgCommands::listIgnored)
                .then(Commands.argument("player", StringArgumentType.word()).executes(c -> toggle(c, StringArgumentType.getString(c, "player")))));
    }

    private static int send(CommandContext<CommandSourceStack> c, ServerPlayer to, String text) throws CommandSyntaxException {
        ServerPlayer from = c.getSource().getPlayerOrException();
        if (!Guard.realPlayer(from)) {
            return 0;
        }
        if (fr.eriniumgroup.skyzer.essentials.util.Hidden.isHidden(to) && !fr.eriniumgroup.skyzer.essentials.inspect.InspectEvents.canSeeHidden(from)) {
            c.getSource().sendFailure(net.minecraft.network.chat.Component.translatable("argument.entity.notfound.player"));
            return 0;
        }
        String fromName = from.getGameProfile().getName(), toName = to.getGameProfile().getName();
        from.sendSystemMessage(Texts.tr("essentials.msg.to", toName, text));
        LAST.put(from.getUUID(), to.getUUID());
        if (!IgnoreService.get(from.server).isIgnoring(to.getUUID(), from.getUUID()) || Perms.isStaff(from)) {
            to.sendSystemMessage(Texts.tr("essentials.msg.from", fromName, text));
            LAST.put(to.getUUID(), from.getUUID());
        }
        spies(from, to, text);
        return 1;
    }

    /** Copie au staff qui a activé /spyprivate, sauf si l'un des deux est au-dessus de lui. */
    private static void spies(ServerPlayer from, ServerPlayer to, String text) {
        FlagsData flags = FlagsData.get(from.server);
        for (ServerPlayer s : from.server.getPlayerList().getPlayers()) {
            if (s != from && s != to && flags.has(FlagsData.Flag.SPY, s.getUUID()) && InspectEvents.allowed(s, FlagsData.Flag.SPY)
                    && !StaffShield.blocks(s.createCommandSourceStack(), from.getGameProfile()) && !StaffShield.blocks(s.createCommandSourceStack(), to.getGameProfile())) {
                s.sendSystemMessage(Texts.tr("essentials.msg.spy", from.getGameProfile().getName(), to.getGameProfile().getName(), text).withStyle(ChatFormatting.DARK_GRAY));
            }
        }
    }

    private static int toggle(CommandContext<CommandSourceStack> c, String name) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        var profile = PlayerLookup.resolve(p.server, name);
        if (profile.isEmpty()) {
            c.getSource().sendFailure(Texts.tr("essentials.msg.unknown", name));
            return 0;
        }
        if (profile.get().getId().equals(p.getUUID())) {
            c.getSource().sendFailure(Texts.tr("essentials.msg.self"));
            return 0;
        }
        ServerPlayer online = p.server.getPlayerList().getPlayer(profile.get().getId());
        if (online != null && Perms.isStaff(online)) {
            c.getSource().sendFailure(Texts.tr("essentials.msg.staff"));
            return 0;
        }
        boolean now = IgnoreService.get(p.server).toggle(p.getUUID(), profile.get().getId());
        c.getSource().sendSuccess(() -> Texts.tr(now ? "essentials.msg.ignored" : "essentials.msg.unignored", profile.get().getName()), false);
        return 1;
    }

    private static int listIgnored(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        var ids = IgnoreService.get(p.server).ignored(p.getUUID());
        var rec = fr.eriniumgroup.skyzer.essentials.player.PlayerRecords.get(p.server);
        String names = ids.stream().map(u -> rec.byId(u).map(r -> r.name()).orElse(u.toString())).sorted().reduce((a, b) -> a + ", " + b).orElse("-");
        c.getSource().sendSuccess(() -> Texts.tr("essentials.msg.ignore_list", names), false);
        c.getSource().sendSuccess(() -> Texts.tr("essentials.msg.ignore_help"), false);
        return ids.size();
    }
}
