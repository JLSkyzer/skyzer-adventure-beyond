package fr.eriniumgroup.skyzer.essentials.tpa;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.core.permission.Perms;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.essentials.teleport.TeleportService;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;

import java.util.Optional;

/** {@code /tpa /tpahere /tpaccept /tpdeny /tpcancel /tptoggle}. */
public final class TpaCommands {

    private TpaCommands() {}

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        for (String cmd : new String[]{"tpa", "tpahere"}) {
            boolean here = cmd.equals("tpahere");
            d.register(Commands.literal(cmd).requires(Perms.command(cmd, true))
                    .then(Commands.argument("player", EntityArgument.player()).executes(c -> send(c, here))));
        }
        d.register(Commands.literal("tpcancel").requires(Perms.command("tpcancel", true)).executes(TpaCommands::cancel));
        d.register(Commands.literal("tptoggle").requires(Perms.command("tptoggle", true)).executes(TpaCommands::toggle));
        d.register(Commands.literal("tpaccept").requires(Perms.command("tpaccept", true))
                .executes(c -> answer(c, null, true))
                .then(Commands.argument("player", StringArgumentType.word()).executes(c -> answer(c, StringArgumentType.getString(c, "player"), true))));
        d.register(Commands.literal("tpdeny").requires(Perms.command("tpdeny", true))
                .executes(c -> answer(c, null, false))
                .then(Commands.argument("player", StringArgumentType.word()).executes(c -> answer(c, StringArgumentType.getString(c, "player"), false))));
    }

    private static int cancel(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        int n = TpaService.cancelFrom(c.getSource().getPlayerOrException().getUUID());
        if (n == 0) {
            c.getSource().sendFailure(Texts.tr("essentials.tpa.none"));
        } else {
            c.getSource().sendSuccess(() -> Texts.tr("essentials.tpa.cancelled"), false);
        }
        return n;
    }

    private static int toggle(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        boolean closed = TpaPrefs.get(p.server).toggle(p.getUUID());
        c.getSource().sendSuccess(() -> Texts.tr(closed ? "essentials.tpa.closed" : "essentials.tpa.open"), false);
        return 1;
    }

    /** Réponse à une demande : partie (ou ignorée, sans le dire), joueur caché, demandes refusées, délai pas écoulé. */
    public enum Asked { SENT, HIDDEN, CLOSED, WAIT }

    private static int send(CommandContext<CommandSourceStack> c, boolean here) throws CommandSyntaxException {
        ServerPlayer from = c.getSource().getPlayerOrException(), to = EntityArgument.getPlayer(c, "player");
        if (!Guard.realPlayer(from)) {
            return 0;
        }
        if (from == to) {
            c.getSource().sendFailure(Texts.tr("essentials.tpa.self"));
            return 0;
        }
        Asked asked = ask(from, to, here);
        if (asked != Asked.SENT) {
            if (asked != Asked.WAIT) {
                c.getSource().sendFailure(asked == Asked.CLOSED ? Texts.tr("essentials.tpa.refuses", to.getGameProfile().getName())
                        : Component.translatable("argument.entity.notfound.player"));
            }
            return 0;
        }
        c.getSource().sendSuccess(() -> Texts.tr("essentials.tpa.sent", to.getGameProfile().getName()), false);
        return 1;
    }

    /** Le droit de demander à rejoindre quelqu'un, le même que pour la commande. */
    public static boolean allowed(ServerPlayer from) {
        return Perms.command("tpa", true).test(from.createCommandSourceStack());
    }

    /** Envoie la demande. Qui ignore le demandeur ne se trahit pas : la demande paraît partie. */
    public static Asked ask(ServerPlayer from, ServerPlayer to, boolean here) {
        if (from == to || fr.eriniumgroup.skyzer.essentials.util.Hidden.isHidden(to) && !fr.eriniumgroup.skyzer.essentials.inspect.InspectEvents.canSeeHidden(from)) {
            return Asked.HIDDEN;
        }
        String key = here ? "tpahere" : "tpa";
        if (!TeleportService.ready(from, key)) {
            return Asked.WAIT;
        }
        if (fr.eriniumgroup.skyzer.essentials.chat.IgnoreService.get(from.server).isIgnoring(to.getUUID(), from.getUUID()) && !Perms.isStaff(from)) {
            TeleportService.used(from, key);
            return Asked.SENT;
        }
        if (TpaPrefs.get(from.server).refuses(to.getUUID()) && !Perms.isStaff(from)) {
            return Asked.CLOSED;
        }
        TeleportService.used(from, key);
        TpaService.request(from, to, here);
        String name = from.getGameProfile().getName();
        MutableComponent msg = Texts.tr(here ? "essentials.tpa.incoming_here" : "essentials.tpa.incoming", name).append(Component.literal(" "))
                .append(Component.translatable("skyzer_beyond.essentials.tpa.accept").withStyle(s -> s.withColor(ChatFormatting.GREEN)
                        .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/tpaccept " + name))))
                .append(Component.literal(" "))
                .append(Component.translatable("skyzer_beyond.essentials.tpa.deny").withStyle(s -> s.withColor(ChatFormatting.RED)
                        .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/tpdeny " + name))));
        to.sendSystemMessage(msg);
        return Asked.SENT;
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
