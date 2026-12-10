package fr.eriniumgroup.skyzer.contracts.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.contracts.ContractsConfig;
import fr.eriniumgroup.skyzer.contracts.ContractsFiles;
import fr.eriniumgroup.skyzer.contracts.collect.ContractPoolCache;
import fr.eriniumgroup.skyzer.contracts.gen.ContractPools;
import fr.eriniumgroup.skyzer.contracts.gen.Exclusion;
import fr.eriniumgroup.skyzer.contracts.gen.ExclusionReason;
import fr.eriniumgroup.skyzer.core.command.SkzRoot;
import fr.eriniumgroup.skyzer.core.permission.Perms;
import fr.eriniumgroup.skyzer.core.persistence.AtomicFiles;
import fr.eriniumgroup.skyzer.core.persistence.WorldPaths;
import fr.eriniumgroup.skyzer.core.text.Texts;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;

import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** {@code /skz contracts report|rebuild}. */
public final class ContractsCommands {

    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd-HHmm");

    private ContractsCommands() {}

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(SkzRoot.literal().then(Commands.literal("contracts")
                .then(Commands.literal("report").requires(Perms.command("skz.contracts.report", false))
                        .executes(ContractsCommands::report))
                .then(Commands.literal("rebuild").requires(Perms.command("skz.contracts.rebuild", false))
                        .executes(ContractsCommands::rebuild))));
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
            SkyzerBeyond.LOGGER.error("[Contrats] rapport impossible à écrire : {}", file, e);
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
