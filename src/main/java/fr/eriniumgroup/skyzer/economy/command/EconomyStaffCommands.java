package fr.eriniumgroup.skyzer.economy.command;

import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.core.permission.Perms;
import fr.eriniumgroup.skyzer.core.persistence.WorldPaths;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.economy.BalanceEntry;
import fr.eriniumgroup.skyzer.economy.EconomyService;
import fr.eriniumgroup.skyzer.economy.Money;
import fr.eriniumgroup.skyzer.economy.journal.TransactionJournal;
import fr.eriniumgroup.skyzer.exchange.order.BuyOrder;
import fr.eriniumgroup.skyzer.exchange.order.OrderData;
import fr.eriniumgroup.skyzer.exchange.order.OrderService;
import fr.eriniumgroup.skyzer.messenger.MessengerService;
import fr.eriniumgroup.skyzer.messenger.flight.FlightStatus;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.UuidArgument;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.stream.Stream;

/**
 * Outils du staff : {@code /eco stats [jours]}, {@code /eco search <jour> [joueur] [page]}, {@code /eco orders|trips [joueur]}
 * et {@code /eco cancel}. Les journaux se lisent hors du fil du serveur.
 */
@Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID)
public final class EconomyStaffCommands {

    private static final int PAGE = 10;

    private EconomyStaffCommands() {}

    @SubscribeEvent
    public static void register(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("eco").requires(Perms.command("eco", false))
                .then(Commands.literal("stats").requires(Perms.command("eco.stats", false))
                        .executes(c -> stats(c.getSource(), 1))
                        .then(Commands.argument("days", IntegerArgumentType.integer(1, 366))
                                .executes(c -> stats(c.getSource(), IntegerArgumentType.getInteger(c, "days")))))
                .then(Commands.literal("search").requires(Perms.command("eco.history", false))
                        .then(Commands.argument("day", StringArgumentType.word())
                                .suggests((c, b) -> b.suggest(LocalDate.now().toString()).suggest(LocalDate.now().minusDays(1).toString()).buildFuture())
                                .executes(c -> search(c, null, 1))
                                .then(Commands.argument("player", StringArgumentType.word()).suggests(EconomyCommands.NAMES)
                                        .executes(c -> search(c, StringArgumentType.getString(c, "player"), 1))
                                        .then(Commands.argument("page", IntegerArgumentType.integer(1))
                                                .executes(c -> search(c, StringArgumentType.getString(c, "player"), IntegerArgumentType.getInteger(c, "page")))))))
                .then(Commands.literal("orders").requires(Perms.command("eco.cancel", false))
                        .executes(c -> orders(c.getSource(), null))
                        .then(Commands.argument("player", StringArgumentType.word()).suggests(EconomyCommands.NAMES)
                                .executes(c -> withPlayer(c, id -> orders(c.getSource(), id)))))
                .then(Commands.literal("trips").requires(Perms.command("eco.cancel", false))
                        .executes(c -> trips(c.getSource(), null))
                        .then(Commands.argument("player", StringArgumentType.word()).suggests(EconomyCommands.NAMES)
                                .executes(c -> withPlayer(c, id -> trips(c.getSource(), id)))))
                .then(Commands.literal("cancel").requires(Perms.command("eco.cancel", false))
                        .then(Commands.literal("order").then(Commands.argument("id", UuidArgument.uuid())
                                .executes(c -> cancelled(c, OrderService.cancelByStaff(c.getSource().getServer(), UuidArgument.getUuid(c, "id"))))))
                        .then(Commands.literal("trip").then(Commands.argument("id", UuidArgument.uuid())
                                .executes(c -> cancelled(c, MessengerService.get(c.getSource().getServer()).cancelTrip(UuidArgument.getUuid(c, "id"))))))));
    }

    private static Locale locale(CommandSourceStack s) {
        return s.getEntity() instanceof ServerPlayer p ? Money.locale(p) : Locale.ENGLISH;
    }

    private static int withPlayer(CommandContext<CommandSourceStack> c, java.util.function.ToIntFunction<UUID> run) {
        String name = StringArgumentType.getString(c, "player");
        Optional<UUID> id = EconomyService.get(c.getSource().getServer()).findByName(name);
        if (id.isEmpty()) {
            c.getSource().sendFailure(Texts.tr("economy.cmd.unknown_player", name));
            return 0;
        }
        return run.applyAsInt(id.get());
    }

    // --- journaux ---

    /** Créé et détruit par type d'opération, sur les lignes données. Une ligne à un seul côté crée ou détruit de l'argent. */
    static final class Flow {
        long created, destroyed, moved;

        static Map<String, Flow> of(Stream<JsonObject> lines) {
            Map<String, Flow> out = new TreeMap<>();
            lines.filter(o -> o.has("type") && o.has("cents")).forEach(o -> {
                Flow f = out.computeIfAbsent(o.get("type").getAsString(), k -> new Flow());
                long cents = o.get("cents").getAsLong();
                if (o.has("from") && o.has("to")) {
                    f.moved += cents;
                } else if (o.has("to")) {
                    f.created += cents;
                } else {
                    f.destroyed += cents;
                }
            });
            return out;
        }
    }

    @Nullable
    private static JsonObject parse(String line) {
        try {
            return JsonParser.parseString(line).getAsJsonObject();
        } catch (JsonParseException | IllegalStateException e) {
            return null; // ligne coupée par un arrêt brutal
        }
    }

    /** Lit les journaux de ces jours en arrière-plan, puis rend la main au fil du serveur. */
    private static void read(MinecraftServer server, List<LocalDate> days, Consumer<List<JsonObject>> then) {
        Path dir = WorldPaths.of(server, "economy");
        CompletableFuture.supplyAsync(() -> {
            TransactionJournal.flush();
            List<JsonObject> out = new ArrayList<>();
            for (LocalDate day : days) {
                Path file = dir.resolve("transactions-" + day + ".log");
                if (Files.isRegularFile(file)) {
                    try (Stream<String> lines = Files.lines(file, StandardCharsets.UTF_8)) {
                        lines.map(EconomyStaffCommands::parse).filter(java.util.Objects::nonNull).forEach(out::add);
                    } catch (IOException | java.io.UncheckedIOException e) {
                        SkyzerBeyond.LOGGER.warn("[skyzer_beyond] could not read {}", file, e);
                    }
                }
            }
            return out;
        }).thenAcceptAsync(then, server);
    }

    private static int stats(CommandSourceStack src, int days) {
        EconomyService eco = EconomyService.get(src.getServer());
        Locale l = locale(src);
        List<BalanceEntry> all = eco.top(Integer.MAX_VALUE, id -> false);
        java.math.BigInteger total = all.stream().map(b -> java.math.BigInteger.valueOf(b.cents())).reduce(java.math.BigInteger.ZERO, java.math.BigInteger::add);
        long held = OrderData.get(src.getServer()).all().stream().mapToLong(BuyOrder::heldCents).sum();
        src.sendSuccess(() -> Texts.tr("economy.cmd.stats.head", Money.format(total.min(java.math.BigInteger.valueOf(Money.MAX_CENTS)).longValue(), l), all.size(),
                Money.format(held, l)), false);
        List<LocalDate> list = Stream.iterate(LocalDate.now(), d -> d.minusDays(1)).limit(days).toList();
        read(src.getServer(), list, lines -> {
            Map<String, Flow> flows = Flow.of(lines.stream());
            src.sendSuccess(() -> Texts.tr("economy.cmd.stats.since", days, Money.format(flows.values().stream().mapToLong(f -> f.created).sum(), l),
                    Money.format(flows.values().stream().mapToLong(f -> f.destroyed).sum(), l)), false);
            flows.forEach((type, f) -> src.sendSuccess(() -> Texts.tr("economy.cmd.stats.line", type, Money.format(f.created, l),
                    Money.format(f.destroyed, l), Money.format(f.moved, l)), false));
        });
        return 1;
    }

    private static boolean concerns(JsonObject o, String name) {
        return Stream.of("from", "to").anyMatch(k -> o.has(k) && o.getAsJsonObject(k).get("name").getAsString().equalsIgnoreCase(name));
    }

    private static String side(JsonObject o, String k) {
        return o.has(k) ? o.getAsJsonObject(k).get("name").getAsString() : "-";
    }

    private static int search(CommandContext<CommandSourceStack> c, @Nullable String player, int page) {
        CommandSourceStack src = c.getSource();
        LocalDate day;
        try {
            day = LocalDate.parse(StringArgumentType.getString(c, "day"));
        } catch (DateTimeParseException e) {
            src.sendFailure(Texts.tr("economy.cmd.search.bad_day", LocalDate.now().toString()));
            return 0;
        }
        Locale l = locale(src);
        read(src.getServer(), List.of(day), lines -> {
            List<JsonObject> found = new ArrayList<>(lines.stream().filter(o -> o.has("cents") && (player == null || concerns(o, player))).toList());
            Collections.reverse(found);
            int pages = Math.max(1, (found.size() + PAGE - 1) / PAGE), at = Math.min(page, pages);
            if (found.isEmpty()) {
                src.sendFailure(Texts.tr("economy.cmd.history.empty"));
                return;
            }
            src.sendSuccess(() -> Texts.tr("economy.cmd.search.head", day.toString(), found.size(), at, pages), false);
            for (JsonObject o : found.subList((at - 1) * PAGE, Math.min(found.size(), at * PAGE))) {
                String time = java.time.Instant.parse(o.get("t").getAsString()).atZone(java.time.ZoneId.systemDefault()).toLocalTime().withNano(0).toString();
                src.sendSuccess(() -> Texts.tr("economy.cmd.search.line", time, o.get("type").getAsString(), side(o, "from"), side(o, "to"),
                        Money.format(o.get("cents").getAsLong(), l), o.get("ref").getAsString()), false);
            }
        });
        return 1;
    }

    // --- annuler et rembourser ---

    private static Component cancelButton(String what, UUID id) {
        return Texts.tr("economy.cmd.cancel.button").withStyle(s -> s.withColor(ChatFormatting.RED)
                .withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, "/eco cancel " + what + " " + id))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Texts.tr("economy.cmd.cancel.tip"))));
    }

    private static int orders(CommandSourceStack src, @Nullable UUID player) {
        List<BuyOrder> all = OrderData.get(src.getServer()).all().stream().filter(o -> player == null || o.buyer().equals(player)).toList();
        if (all.isEmpty()) {
            src.sendFailure(Texts.tr("economy.cmd.cancel.none"));
        }
        Locale l = locale(src);
        all.stream().limit(2 * PAGE).forEach(o -> src.sendSuccess(() -> Texts.tr("economy.cmd.cancel.order", o.buyerName(), o.remaining(),
                o.template().getHoverName(), Money.format(o.heldCents(), l)).append(" ").append(cancelButton("order", o.id())), false));
        return all.size();
    }

    private static int trips(CommandSourceStack src, @Nullable UUID player) {
        MinecraftServer server = src.getServer();
        List<MessengerService.OwnedTrip> all = MessengerService.get(server).trips(player, server.overworld().getGameTime());
        if (all.isEmpty()) {
            src.sendFailure(Texts.tr("economy.cmd.cancel.none"));
        }
        all.stream().limit(2 * PAGE).forEach(t -> {
            FlightStatus s = t.status();
            Component goods = s.cargo().isEmpty() ? Component.literal("-") : Component.literal(s.cargo().get(0).getCount() + " × ").append(s.cargo().get(0).getHoverName());
            src.sendSuccess(() -> Texts.tr("economy.cmd.cancel.trip", EconomyService.get(server).nameOf(t.owner()),
                    Component.translatable("skyzer_beyond.messenger.phase." + s.phase().name().toLowerCase(Locale.ROOT)), goods, s.approxPos(), s.dimension())
                    .append(" ").append(cancelButton("trip", s.flightId())), false);
        });
        return all.size();
    }

    private static int cancelled(CommandContext<CommandSourceStack> c, boolean ok) {
        if (ok) {
            c.getSource().sendSuccess(() -> Texts.tr("economy.cmd.cancel.done"), true);
            return 1;
        }
        c.getSource().sendFailure(Texts.tr("economy.cmd.cancel.failed"));
        return 0;
    }
}
