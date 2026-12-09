package fr.eriniumgroup.skyzer.essentials.tpa;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.core.permission.Perms;
import fr.eriniumgroup.skyzer.core.text.Texts;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;

import java.util.Optional;

/** {@code /tpa /tpahere /tpaccept /tpdeny}. */
public final class TpaCommands {

    private TpaCommands() {}

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        for (String cmd : new String[]{"tpa", "tpahere"}) {
            boolean here = cmd.equals("tpahere");
            d.register(Commands.literal(cmd).requires(Perms.command(cmd, true))
                    .then(Commands.argument("joueur", EntityArgument.player()).executes(c -> send(c, here))));
        }
        d.register(Commands.literal("tpaccept").requires(Perms.command("tpaccept", true))
                .executes(c -> answer(c, null, true))
                .then(Commands.argument("joueur", StringArgumentType.word()).executes(c -> answer(c, StringArgumentType.getString(c, "joueur"), true))));
        d.register(Commands.literal("tpdeny").requires(Perms.command("tpdeny", true))
                .executes(c -> answer(c, null, false))
                .then(Commands.argument("joueur", StringArgumentType.word()).executes(c -> answer(c, StringArgumentType.getString(c, "joueur"), false))));
    }

    private static int send(CommandContext<CommandSourceStack> c, boolean here) throws CommandSyntaxException {
        ServerPlayer from = c.getSource().getPlayerOrException(), to = EntityArgument.getPlayer(c, "joueur");
        if (!Guard.realPlayer(from)) {
            return 0;
        }
        if (fr.eriniumgroup.skyzer.essentials.util.Hidden.isHidden(to) && !fr.eriniumgroup.skyzer.essentials.inspect.InspectEvents.canSeeHidden(from)) {
            c.getSource().sendFailure(Component.translatable("argument.entity.notfound.player"));
            return 0;
        }
        if (from == to) {
            c.getSource().sendFailure(Texts.tr("essentials.tpa.self"));
            return 0;
        }
        if (fr.eriniumgroup.skyzer.essentials.chat.IgnoreService.get(from.server).isIgnoring(to.getUUID(), from.getUUID()) && !Perms.isStaff(from)) {
            c.getSource().sendSuccess(() -> Texts.tr("essentials.tpa.sent", to.getGameProfile().getName()), false);
            return 1;
        }
        TpaService.request(from, to, here);
        String name = from.getGameProfile().getName();
        MutableComponent msg = Texts.tr(here ? "essentials.tpa.incoming_here" : "essentials.tpa.incoming", name).append(Component.literal(" "))
                .append(Component.translatable("skyzer_beyond.essentials.tpa.accept").withStyle(s -> s.withColor(ChatFormatting.GREEN)
                        .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/tpaccept " + name))))
                .append(Component.literal(" "))
                .append(Component.translatable("skyzer_beyond.essentials.tpa.deny").withStyle(s -> s.withColor(ChatFormatting.RED)
                        .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/tpdeny " + name))));
        to.sendSystemMessage(msg);
        c.getSource().sendSuccess(() -> Texts.tr("essentials.tpa.sent", to.getGameProfile().getName()), false);
        return 1;
    }

    private static int answer(CommandContext<CommandSourceStack> c, String fromName, boolean accept) throws CommandSyntaxException {
        ServerPlayer to = c.getSource().getPlayerOrException();
        java.util.UUID fromId = null;
        if (fromName != null) {
            Optional<ServerPlayer> f = to.server.getPlayerList().getPlayers().stream().filter(p -> p.getGameProfile().getName().equalsIgnoreCase(fromName)).findFirst();
            if (f.isEmpty()) {
                c.getSource().sendFailure(Texts.tr("essentials.tpa.none"));
                return 0;
            }
            fromId = f.get().getUUID();
        }
        Optional<TpaService.TpaRequest> r = TpaService.find(to.server, to.getUUID(), fromId);
        if (r.isEmpty()) {
            c.getSource().sendFailure(Texts.tr("essentials.tpa.none"));
            return 0;
        }
        if (!accept) {
            TpaService.remove(r.get());
            ServerPlayer from = to.server.getPlayerList().getPlayer(r.get().from());
            if (from != null) {
                from.sendSystemMessage(Texts.tr("essentials.tpa.denied", to.getGameProfile().getName()));
            }
            c.getSource().sendSuccess(() -> Texts.tr("essentials.tpa.deny_done"), false);
            return 1;
        }
        return TpaService.accept(to.server, r.get()) ? 1 : 0;
    }
}
