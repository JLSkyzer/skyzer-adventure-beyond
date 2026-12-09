package fr.eriniumgroup.skyzer.economy.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.core.permission.Perms;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.economy.*;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.UUID;

/** {@code /balance}, {@code /pay}, {@code /baltop}, {@code /eco} : des racines fixées par le cahier (§5.3). */
@Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID)
public final class EconomyCommands {

    private static final int PAGE = 10;
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneId.systemDefault());
    private static final SuggestionProvider<CommandSourceStack> NAMES = (c, b) ->
            SharedSuggestionProvider.suggest(EconomyService.get(c.getSource().getServer()).knownNames(), b);

    private EconomyCommands() {}

    @SubscribeEvent
    public static void register(RegisterCommandsEvent e) {
        var d = e.getDispatcher();
        d.register(Commands.literal("balance").requires(Perms.command("balance", true))
                .executes(c -> balanceSelf(c))
                .then(Commands.argument("joueur", StringArgumentType.word()).suggests(NAMES)
                        .requires(Perms.command("balance.others", false)).executes(EconomyCommands::balanceOf)));
        d.register(Commands.literal("pay").requires(Perms.command("pay", true))
                .then(Commands.argument("joueur", StringArgumentType.word()).suggests(NAMES)
                        .then(Commands.argument("montant", StringArgumentType.greedyString()).executes(EconomyCommands::pay))));
        d.register(Commands.literal("baltop").requires(Perms.command("baltop", true))
                .executes(c -> baltop(c, 1))
                .then(Commands.argument("page", IntegerArgumentType.integer(1)).executes(c -> baltop(c, IntegerArgumentType.getInteger(c, "page")))));
        d.register(Commands.literal("eco").requires(Perms.command("eco", false))
                .then(amountCmd("give", "eco.give", EconomyCommands::ecoGive))
                .then(amountCmd("take", "eco.take", EconomyCommands::ecoTake))
                .then(amountCmd("set", "eco.set", EconomyCommands::ecoSet))
                .then(Commands.literal("history").requires(Perms.command("eco.history", false))
                        .then(Commands.argument("joueur", StringArgumentType.word()).suggests(NAMES)
                                .executes(c -> history(c, 1))
                                .then(Commands.argument("page", IntegerArgumentType.integer(1)).executes(c -> history(c, IntegerArgumentType.getInteger(c, "page")))))));
    }

    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> amountCmd(String name, String node,
            com.mojang.brigadier.Command<CommandSourceStack> run) {
        return Commands.literal(name).requires(Perms.command(node, false))
                .then(Commands.argument("joueur", StringArgumentType.word()).suggests(NAMES)
                        .then(Commands.argument("montant", StringArgumentType.greedyString()).executes(run)));
    }

    private static Locale locale(CommandSourceStack s) {
        return s.getEntity() instanceof ServerPlayer p ? Money.locale(p) : Locale.ENGLISH;
    }

    private static Optional<UUID> target(CommandContext<CommandSourceStack> c) {
        String name = StringArgumentType.getString(c, "joueur");
        Optional<UUID> id = EconomyService.get(c.getSource().getServer()).findByName(name);
        if (id.isEmpty()) {
            c.getSource().sendFailure(Texts.tr("economy.cmd.unknown_player", name));
        }
        return id;
    }

    private static OptionalLong amount(CommandContext<CommandSourceStack> c) {
        OptionalLong m = Money.parse(StringArgumentType.getString(c, "montant"));
        if (m.isEmpty()) {
            c.getSource().sendFailure(Texts.tr("economy.error.invalid_amount"));
        }
        return m;
    }

    private static int balanceSelf(CommandContext<CommandSourceStack> c) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        long b = EconomyService.get(c.getSource().getServer()).balance(p.getUUID());
        c.getSource().sendSuccess(() -> Texts.tr("economy.cmd.balance", Money.format(b, Money.locale(p))), false);
        return 1;
    }

    private static int balanceOf(CommandContext<CommandSourceStack> c) {
        Optional<UUID> id = target(c);
        if (id.isEmpty()) {
            return 0;
        }
        EconomyService e = EconomyService.get(c.getSource().getServer());
        c.getSource().sendSuccess(() -> Texts.tr("economy.cmd.balance_of", e.nameOf(id.get()), Money.format(e.balance(id.get()), locale(c.getSource()))), false);
        return 1;
    }

    private static int pay(CommandContext<CommandSourceStack> c) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        if (!Guard.realPlayer(p)) {
            return 0;
        }
        Optional<UUID> to = target(c);
        OptionalLong m = amount(c);
        if (to.isEmpty() || m.isEmpty()) {
            return 0;
        }
        var server = c.getSource().getServer();
        int bp = EconomyConfig.payTaxBasisPoints();
        TxResult r = PaymentService.pay(server, p.getUUID(), to.get(), m.getAsLong(), bp, "pay");
        if (!r.ok()) {
            c.getSource().sendFailure(r.error());
            return 0;
        }
        long tax = PaymentMath.tax(m.getAsLong(), bp);
        Locale l = Money.locale(p);
        String who = EconomyService.get(server).nameOf(to.get());
        c.getSource().sendSuccess(() -> Texts.tr("economy.cmd.pay.done", Money.format(m.getAsLong(), l), who,
                Money.format(tax, l), Money.format(r.balanceAfter(), l)), false);
        return 1;
    }

    private static boolean hidden(net.minecraft.server.MinecraftServer s, UUID id) {
        ServerPlayer p = s.getPlayerList().getPlayer(id);
        return p != null ? Perms.has(p, "skyzer_beyond.economy.baltop_hidden", false)
                : fr.eriniumgroup.api.RankAPI.hasPermission(id, "skyzer_beyond.economy.baltop_hidden", false);
    }

    private static int baltop(CommandContext<CommandSourceStack> c, int page) {
        var server = c.getSource().getServer();
        EconomyService e = EconomyService.get(server);
        List<BalanceEntry> all = e.top(page * PAGE, id -> hidden(server, id));
        int from = (page - 1) * PAGE;
        if (from >= all.size()) {
            c.getSource().sendFailure(Texts.tr("economy.cmd.baltop.empty"));
            return 0;
        }
        Locale l = locale(c.getSource());
        c.getSource().sendSuccess(() -> Texts.tr("economy.cmd.baltop.head", page), false);
        for (int i = from; i < all.size(); i++) {
            BalanceEntry b = all.get(i);
            int rank = i + 1;
            c.getSource().sendSuccess(() -> Texts.tr("economy.cmd.baltop.line", rank, b.name(), Money.format(b.cents(), l)), false);
        }
        return 1;
    }

    private static int ecoGive(CommandContext<CommandSourceStack> c) {
        Optional<UUID> id = target(c);
        OptionalLong m = amount(c);
        if (id.isEmpty() || m.isEmpty()) {
            return 0;
        }
        EconomyService e = EconomyService.get(c.getSource().getServer());
        TxResult r = e.credit(id.get(), m.getAsLong(), TxType.ADMIN, "admin:" + c.getSource().getTextName());
        return report(c, r, id.get());
    }

    private static int ecoTake(CommandContext<CommandSourceStack> c) {
        Optional<UUID> id = target(c);
        OptionalLong m = amount(c);
        if (id.isEmpty() || m.isEmpty()) {
            return 0;
        }
        EconomyService e = EconomyService.get(c.getSource().getServer());
        TxResult r = e.debit(id.get(), m.getAsLong(), TxType.ADMIN, "admin:" + c.getSource().getTextName());
        return report(c, r, id.get());
    }

    private static int ecoSet(CommandContext<CommandSourceStack> c) {
        Optional<UUID> id = target(c);
        OptionalLong m = amount(c);
        if (id.isEmpty() || m.isEmpty()) {
            return 0;
        }
        EconomyService e = EconomyService.get(c.getSource().getServer());
        long cur = e.balance(id.get());
        String ref = "admin:" + c.getSource().getTextName();
        TxResult r = m.getAsLong() > cur ? e.credit(id.get(), m.getAsLong() - cur, TxType.ADMIN, ref)
                : m.getAsLong() < cur ? e.debit(id.get(), cur - m.getAsLong(), TxType.ADMIN, ref) : TxResult.ok(cur);
        return report(c, r, id.get());
    }

    private static int report(CommandContext<CommandSourceStack> c, TxResult r, UUID id) {
        EconomyService e = EconomyService.get(c.getSource().getServer());
        if (!r.ok()) {
            c.getSource().sendFailure(Texts.tr("economy.cmd.eco.failed", r.error(), Money.format(r.balanceAfter(), locale(c.getSource()))));
            return 0;
        }
        c.getSource().sendSuccess(() -> Texts.tr("economy.cmd.eco.done", e.nameOf(id), Money.format(r.balanceAfter(), locale(c.getSource()))), true);
        return 1;
    }

    private static int history(CommandContext<CommandSourceStack> c, int page) {
        Optional<UUID> id = target(c);
        if (id.isEmpty()) {
            return 0;
        }
        EconomyService e = EconomyService.get(c.getSource().getServer());
        List<TxRecord> h = e.history(id.get());
        int from = (page - 1) * PAGE;
        if (from >= h.size()) {
            c.getSource().sendFailure(Texts.tr("economy.cmd.history.empty"));
            return 0;
        }
        Locale l = locale(c.getSource());
        for (int i = from; i < Math.min(h.size(), from + PAGE); i++) {
            TxRecord r = h.get(i);
            c.getSource().sendSuccess(() -> Texts.tr("economy.cmd.history.line", DATE.format(Instant.ofEpochMilli(r.time())), r.type().name(),
                    Money.format(r.delta(), l), Money.format(r.balanceAfter(), l), r.counterpart().isEmpty() ? "-" : r.counterpart(), r.ref()), false);
        }
        return 1;
    }
}
