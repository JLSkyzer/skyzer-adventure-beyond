package fr.eriniumgroup.skyzer.contracts.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.contracts.ContractService;
import fr.eriniumgroup.skyzer.contracts.ContractTargets;
import fr.eriniumgroup.skyzer.contracts.ContractsConfig;
import fr.eriniumgroup.skyzer.contracts.ContractsFiles;
import fr.eriniumgroup.skyzer.contracts.collect.ContractPoolCache;
import fr.eriniumgroup.skyzer.contracts.gen.ContractPools;
import fr.eriniumgroup.skyzer.contracts.gen.Exclusion;
import fr.eriniumgroup.skyzer.contracts.gen.ExclusionReason;
import fr.eriniumgroup.skyzer.contracts.gen.PoolTarget;
import fr.eriniumgroup.skyzer.contracts.model.Contract;
import fr.eriniumgroup.skyzer.contracts.web.ContractsViews;
import fr.eriniumgroup.skyzer.core.command.SkzRoot;
import fr.eriniumgroup.skyzer.core.permission.Perms;
import fr.eriniumgroup.skyzer.core.persistence.AtomicFiles;
import fr.eriniumgroup.skyzer.core.persistence.WorldPaths;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.crew.Crew;
import fr.eriniumgroup.skyzer.crew.CrewCommands;
import fr.eriniumgroup.skyzer.crew.CrewService;
import fr.eriniumgroup.skyzer.crew.contract.CrewContracts;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiPredicate;

/** {@code /skz contracts report|rebuild|why|player|crew}. */
public final class ContractsCommands {

    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd-HHmm");

    private ContractsCommands() {}

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(SkzRoot.literal().then(Commands.literal("contracts")
                .then(Commands.literal("report").requires(Perms.command("skz.contracts.report", false))
                        .executes(ContractsCommands::report))
                .then(Commands.literal("rebuild").requires(Perms.command("skz.contracts.rebuild", false))
                        .executes(ContractsCommands::rebuild))
                .then(Commands.literal("why").requires(Perms.command("skz.contracts.report", false))
                        .then(Commands.argument("target", ResourceLocationArgument.id())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(ContractPoolCache.pools().why().keySet(), b))
                                .executes(ContractsCommands::why)))
                .then(Commands.literal("player").requires(Perms.command("skz.contracts.manage", false))
                        .then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.literal("view").executes(ContractsCommands::view))
                                .then(Commands.literal("replace").then(Commands.argument("number", IntegerArgumentType.integer(1, 99))
                                        .executes(ContractsCommands::replace)))
                                .then(Commands.literal("reset").executes(ContractsCommands::reset))))
                .then(Commands.literal("crew").requires(Perms.command("skz.contracts.manage", false))
                        .then(CrewCommands.crewArg()
                                .then(Commands.literal("view").executes(c -> onCrew(c, (s, crew) -> {
                                    Contract k = s.current(crew);
                                    say(c.getSource(), k == null ? Texts.tr("contracts.cmd.no_contract") : line(1, k));
                                    return k != null;
                                })))
                                .then(Commands.literal("replace").executes(c -> onCrew(c, (s, crew) ->
                                        told(c.getSource(), s.replaceForStaff(crew), crew.name()))))
                                .then(Commands.literal("reset").executes(c -> onCrew(c, (s, crew) ->
                                        told(c.getSource(), s.resetForStaff(crew), crew.name()))))))));
    }

    /** Pourquoi une cible a cette difficulté, ou pourquoi elle est écartée. */
    private static int why(CommandContext<CommandSourceStack> c) {
        if (disabled(c)) {
            return 0;
        }
        String id = ResourceLocationArgument.getId(c, "target").toString();
        ContractPools pools = ContractPoolCache.pools();
        int found = 0;
        for (List<PoolTarget> list : List.of(pools.items(), pools.entities(), pools.bosses(), pools.biomes(),
                pools.structures(), pools.dimensions())) {
            for (PoolTarget t : list) {
                if (t.id().equals(id)) {
                    found++;
                    say(c.getSource(), Texts.tr("contracts.cmd.why", ContractTargets.name(t.kind(), id),
                            Texts.tr("contracts.ui.difficulty." + t.difficulty().id()), t.act(),
                            Component.literal(pools.why().getOrDefault(id, "-"))));
                }
            }
        }
        for (Exclusion e : pools.report().exclusions()) {
            if (e.id().equals(id)) {
                found++;
                say(c.getSource(), Texts.tr("contracts.cmd.why_not", id, Component.literal((e.reason() + " " + e.detail()).strip())));
            }
        }
        if (found == 0) {
            c.getSource().sendFailure(Texts.tr("contracts.cmd.why_unknown", id));
        }
        return found;
    }

    private static Component line(int n, Contract k) {
        return Texts.tr("contracts.cmd.line", n, ContractTargets.label(k), k.progress, k.required,
                Texts.tr("contracts.ui.difficulty." + k.difficulty.id()), Texts.tr("contracts.ui." + k.period.id()));
    }

    private static int view(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        if (disabled(c)) {
            return 0;
        }
        ServerPlayer p = EntityArgument.getPlayer(c, "player");
        List<Contract> list = ContractsViews.sorted(p, null);
        if (list.isEmpty()) {
            say(c.getSource(), Texts.tr("contracts.cmd.no_contract"));
        }
        for (int i = 0; i < list.size(); i++) {
            say(c.getSource(), line(i + 1, list.get(i)));
        }
        return list.size();
    }

    private static int replace(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        if (disabled(c)) {
            return 0;
        }
        ServerPlayer p = EntityArgument.getPlayer(c, "player");
        List<Contract> list = ContractsViews.sorted(p, null);
        int n = IntegerArgumentType.getInteger(c, "number");
        boolean done = n <= list.size() && ContractService.get(p.server).replaceForStaff(p, list.get(n - 1).id);
        return told(c.getSource(), done, p.getGameProfile().getName()) ? 1 : 0;
    }

    private static int reset(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        if (disabled(c)) {
            return 0;
        }
        ServerPlayer p = EntityArgument.getPlayer(c, "player");
        ContractService.get(p.server).resetForStaff(p);
        return told(c.getSource(), true, p.getGameProfile().getName()) ? 1 : 0;
    }

    private static boolean told(CommandSourceStack source, boolean done, String who) {
        if (done) {
            source.sendSuccess(() -> Texts.tr("contracts.cmd.changed", who), true);
        } else {
            source.sendFailure(Texts.tr("contracts.cmd.unchanged"));
        }
        return done;
    }

    private static int onCrew(CommandContext<CommandSourceStack> c, BiPredicate<CrewContracts, Crew> action) {
        if (disabled(c)) {
            return 0;
        }
        MinecraftServer server = c.getSource().getServer();
        Crew crew = CrewService.get(server).byName(StringArgumentType.getString(c, "crew")).orElse(null);
        if (crew == null) {
            c.getSource().sendFailure(Texts.tr("crew.ui.msg.unknown_crew"));
            return 0;
        }
        return action.test(CrewContracts.get(server), crew) ? 1 : 0;
    }

    private static boolean disabled(CommandContext<CommandSourceStack> c) {
        if (ContractsConfig.enabled()) {
            return false;
        }
        c.getSource().sendFailure(Texts.tr("contracts.disabled"));
        return true;
    }

    private static void say(CommandSourceStack source, Component message) {
        source.sendSuccess(() -> message, false);
    }

    private static int report(CommandContext<CommandSourceStack> c) {
        if (disabled(c)) {
            return 0;
        }
        Path file = writeReport(c.getSource().getServer());
        if (file == null) {
            c.getSource().sendFailure(Texts.tr("contracts.cmd.report_failed"));
            return 0;
        }
        ContractPools pools = ContractPoolCache.pools();
        counters(c.getSource(), pools);
        Map<ExclusionReason, Integer> byReason = new EnumMap<>(ExclusionReason.class);
        for (Exclusion e : pools.report().exclusions()) {
            byReason.merge(e.reason(), 1, Integer::sum);
        }
        byReason.forEach((reason, n) -> say(c.getSource(),
                Texts.tr("contracts.cmd.reason", Component.literal(reason.name()), n)));
        say(c.getSource(), Texts.tr("contracts.cmd.report_written", Component.literal(file.toString())));
        return 1;
    }

    /** Écrit le rapport des pools en cours ; null si l'écriture échoue. */
    public static Path writeReport(MinecraftServer server) {
        Path file = WorldPaths.of(server, "contracts").resolve("report-" + LocalDateTime.now().format(STAMP) + ".txt");
        try {
            List<String> lines = ContractPoolCache.pools().report().lines();
            AtomicFiles.write(file, String.join("\n", lines) + "\n");
            return file;
        } catch (IOException e) {
            SkyzerBeyond.LOGGER.error("[Contracts] could not write the report: {}", file, e);
            return null;
        }
    }

    private static void counters(CommandSourceStack source, ContractPools p) {
        say(source, Texts.tr("contracts.cmd.counters", p.items().size(), p.entities().size(), p.bosses().size(),
                p.biomes().size(), p.structures().size(), p.dimensions().size()));
    }

    private static int rebuild(CommandContext<CommandSourceStack> c) {
        if (disabled(c)) {
            return 0;
        }
        CommandSourceStack source = c.getSource();
        MinecraftServer server = source.getServer();
        for (String error : ContractsFiles.reload()) {
            source.sendFailure(Texts.tr("contracts.cmd.file_refused", Component.literal(error)));
        }
        say(source, Texts.tr("contracts.cmd.rebuilding"));
        ContractPoolCache.rebuild(server).whenComplete((pools, error) -> server.execute(() -> {
            if (error != null) {
                source.sendFailure(Texts.tr("contracts.cmd.rebuild_failed"));
            } else {
                counters(source, pools);
            }
        }));
        return 1;
    }
}
