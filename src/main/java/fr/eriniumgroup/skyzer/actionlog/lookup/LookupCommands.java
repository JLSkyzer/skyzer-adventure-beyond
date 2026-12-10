package fr.eriniumgroup.skyzer.actionlog.lookup;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.logging.LogUtils;
import fr.eriniumgroup.skyzer.actionlog.ActionLogConfig;
import fr.eriniumgroup.skyzer.actionlog.ActionLogService;
import fr.eriniumgroup.skyzer.actionlog.store.StoreQuery;
import fr.eriniumgroup.skyzer.core.command.SkzRoot;
import fr.eriniumgroup.skyzer.core.permission.Perms;
import fr.eriniumgroup.skyzer.core.text.Durations;
import fr.eriniumgroup.skyzer.core.text.Texts;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.util.Locale;
import java.util.Optional;

/** {@code /skz inspect}, {@code /skz lookup}, {@code /skz actionlog stats|purge}. Consultation seule. */
public final class LookupCommands {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final long THREE_DAYS = 3 * 86_400_000L;

    private LookupCommands() {}

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(SkzRoot.literal()
                .then(Commands.literal("inspect").requires(Perms.command("skz.inspect", false))
                        .executes(LookupCommands::inspect))
                .then(Commands.literal("lookup").requires(Perms.command("skz.lookup", false))
                        .executes(c -> {
                            c.getSource().sendFailure(Texts.tr("actionlog.lookup.usage"));
                            return 0;
                        })
                        .then(Commands.literal("page").then(Commands.argument("n", IntegerArgumentType.integer(1))
                                .executes(c -> LookupPages.show(c.getSource(), IntegerArgumentType.getInteger(c, "n")))))
                        .then(Commands.argument("params", StringArgumentType.greedyString()).executes(LookupCommands::lookup)))
                .then(Commands.literal("actionlog").requires(Perms.command("skz.actionlog", false))
                        .then(Commands.literal("stats").executes(LookupCommands::stats))
                        .then(Commands.literal("purge").executes(LookupCommands::purge))));
    }

    private static int inspect(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        boolean on = InspectMode.toggle(p.getUUID());
        p.sendSystemMessage(Texts.tr("actionlog.inspect." + (on ? "on" : "off")).withStyle(ChatFormatting.GOLD));
        return 1;
    }

    private static int lookup(CommandContext<CommandSourceStack> c) {
        CommandSourceStack source = c.getSource();
        int maxRadius = ActionLogConfig.LOOKUP_MAX_RADIUS.get();
        long since = Durations.parse(ActionLogConfig.LOOKUP_DEFAULT_TIME.get()).orElse(THREE_DAYS);
        LookupQuery.Result parsed = LookupQuery.parse(StringArgumentType.getString(c, "params"), since, maxRadius);
        LookupQuery query = parsed.query();
        if (query == null) {
            source.sendFailure(Component.translatable(parsed.errorKey(), maxRadius));
            return 0;
        }
        if (query.radius() >= 0 && source.getEntity() == null) {
            source.sendFailure(Texts.tr("actionlog.lookup.need_position"));
            return 0;
        }
        // Un rayon n'a de sens que dans la dimension où l'on se trouve.
        String dimension = query.radius() >= 0 ? source.getLevel().dimension().location().toString() : null;
        StoreQuery store = query.toStoreQuery(dimension, BlockPos.containing(source.getPosition()), System.currentTimeMillis());
        return run(source, store, null);
    }

    /** Lance la recherche hors tick et affiche la première page quand elle revient sur le fil du serveur. */
    static int run(CommandSourceStack source, StoreQuery query, @Nullable Component empty) {
        MinecraftServer server = source.getServer();
        Optional<ActionLogService> log = ActionLogService.get(server);
        if (log.isEmpty()) {
            source.sendFailure(Texts.tr("actionlog.disabled"));
            return 0;
        }
        ServerPlayer asker = source.getEntity() instanceof ServerPlayer p ? p : null;
        log.get().queryHits(query).whenComplete((hits, error) -> server.execute(() -> {
            if (asker != null && server.getPlayerList().getPlayer(asker.getUUID()) != asker) {
                return;
            }
            if (error != null) {
                LOGGER.error("[skyzer_beyond] recherche dans le journal en échec", error);
                source.sendSystemMessage(Texts.tr("actionlog.lookup.failed").withStyle(ChatFormatting.RED));
                return;
            }
            LookupPages.keep(source, hits);
            if (hits.isEmpty() && empty != null) {
                source.sendSystemMessage(empty);
            } else {
                LookupPages.show(source, 1);
            }
        }));
        return 1;
    }

    private static int stats(CommandContext<CommandSourceStack> c) {
        CommandSourceStack source = c.getSource();
        MinecraftServer server = source.getServer();
        Optional<ActionLogService> found = ActionLogService.get(server);
        if (found.isEmpty()) {
            source.sendFailure(Texts.tr("actionlog.disabled"));
            return 0;
        }
        ActionLogService log = found.get();
        log.sizeOnDisk().thenAccept(size -> server.execute(() -> source.sendSystemMessage(Texts.tr("actionlog.stats",
                String.format(Locale.ROOT, "%.3f", log.metrics().avgMsPerTick()),
                String.format(Locale.ROOT, "%.3f", log.metrics().maxMsPerTick()),
                log.writer().pending(), log.writer().written(), log.writer().bytesWritten() / 1024, size / 1024))));
        return 1;
    }

    private static int purge(CommandContext<CommandSourceStack> c) {
        CommandSourceStack source = c.getSource();
        MinecraftServer server = source.getServer();
        Optional<ActionLogService> log = ActionLogService.get(server);
        if (log.isEmpty()) {
            source.sendFailure(Texts.tr("actionlog.disabled"));
            return 0;
        }
        log.get().purge().whenComplete((removed, error) -> server.execute(() -> source.sendSystemMessage(error != null
                ? Texts.tr("actionlog.lookup.failed").withStyle(ChatFormatting.RED)
                : Texts.tr("actionlog.purge", removed))));
        return 1;
    }
}
