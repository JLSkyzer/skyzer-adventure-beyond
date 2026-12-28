package fr.eriniumgroup.skyzer.essentials.report;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.core.permission.Perms;
import fr.eriniumgroup.skyzer.core.text.Formats;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.essentials.report.ReportService.Report;
import fr.eriniumgroup.skyzer.mail.Mail;
import fr.eriniumgroup.skyzer.mail.MailKind;
import fr.eriniumgroup.skyzer.mail.MailService;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** {@code /report <message>} pour tous ; {@code /reports} et {@code /reports close <numéro>} pour le staff. */
@Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID)
public final class ReportCommands {

    private static final int MAX_CHARS = 250;
    private static final long PAUSE_MS = 60_000;
    private static final Map<UUID, Long> LAST = new HashMap<>();

    private ReportCommands() {}

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("report").requires(Perms.command("report", true))
                .then(Commands.argument("message", StringArgumentType.greedyString()).executes(ReportCommands::report)));
        d.register(Commands.literal("reports").requires(Perms.command("reports", false)).executes(ReportCommands::list)
                .then(Commands.literal("close").then(Commands.argument("number", IntegerArgumentType.integer(1)).executes(ReportCommands::close))));
    }

    private static int report(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        String text = StringArgumentType.getString(c, "message").strip();
        if (!Guard.realPlayer(p) || text.isEmpty()) {
            return 0;
        }
        ReportService svc = ReportService.get(p.server);
        long now = System.currentTimeMillis();
        if (now - LAST.getOrDefault(p.getUUID(), 0L) < PAUSE_MS || svc.openBy(p.getUUID()) >= ReportService.MAX_OPEN) {
            c.getSource().sendFailure(Texts.tr("essentials.report.wait"));
            return 0;
        }
        LAST.put(p.getUUID(), now);
        Report r = svc.add(p.getUUID(), p.getGameProfile().getName(), text.substring(0, Math.min(MAX_CHARS, text.length())),
                p.level().dimension().location() + " " + p.blockPosition().toShortString());
        boolean seen = false;
        for (ServerPlayer s : p.server.getPlayerList().getPlayers()) {
            if (reads(s)) {
                s.sendSystemMessage(Texts.tr("essentials.report.new").withStyle(ChatFormatting.GOLD));
                s.sendSystemMessage(line(r));
                seen |= s != p;
            }
        }
        boolean staff = seen;
        c.getSource().sendSuccess(() -> Texts.tr(staff ? "essentials.report.sent" : "essentials.report.kept"), false);
        return 1;
    }

    private static boolean reads(ServerPlayer p) {
        return Perms.command("reports", false).test(p.createCommandSourceStack());
    }

    /** N° 12, Steve, il y a 3 min, lieu : texte [Traité]. */
    private static MutableComponent line(Report r) {
        return Texts.tr("essentials.report.line", r.number(), r.authorName(), Formats.duration(System.currentTimeMillis() - r.at()), r.place(), r.text())
                .append(Component.literal(" ")).append(Texts.tr("essentials.report.done").withStyle(s -> s.withColor(ChatFormatting.GREEN)
                        .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/reports close " + r.number()))));
    }

    private static int list(CommandContext<CommandSourceStack> c) {
        List<Report> open = ReportService.get(c.getSource().getServer()).open();
        if (open.isEmpty()) {
            c.getSource().sendSuccess(() -> Texts.tr("essentials.report.none"), false);
            return 0;
        }
        open.forEach(r -> c.getSource().sendSuccess(() -> line(r), false));
        return open.size();
    }

    private static int close(CommandContext<CommandSourceStack> c) {
        var server = c.getSource().getServer();
        int n = IntegerArgumentType.getInteger(c, "number");
        var r = ReportService.get(server).close(n);
        if (r.isEmpty()) {
            c.getSource().sendFailure(Texts.tr("essentials.report.unknown", n));
            return 0;
        }
        ServerPlayer author = server.getPlayerList().getPlayer(r.get().author());
        if (author != null) {
            author.sendSystemMessage(Texts.tr("essentials.report.closed"));
        } else {
            MailService.get(server).deliver(r.get().author(), Mail.create(MailKind.SYSTEM, c.getSource().getTextName(), Texts.tr("essentials.report.closed"),
                    r.get().text(), List.of(), 0));
        }
        c.getSource().sendSuccess(() -> Texts.tr("essentials.report.closed_done", n), true);
        return 1;
    }

    /** Le staff absent les trouve en arrivant. */
    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && reads(p)) {
            int n = ReportService.get(p.server).open().size();
            if (n > 0) {
                p.sendSystemMessage(Texts.tr("essentials.report.waiting", n).withStyle(s -> s.withColor(ChatFormatting.GOLD)
                        .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/reports"))));
            }
        }
    }
}
