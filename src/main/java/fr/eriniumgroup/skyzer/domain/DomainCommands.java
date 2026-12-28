package fr.eriniumgroup.skyzer.domain;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import fr.eriniumgroup.skyzer.core.command.SkzRoot;
import fr.eriniumgroup.skyzer.core.permission.Perms;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.crew.Crew;
import fr.eriniumgroup.skyzer.crew.CrewRank;
import fr.eriniumgroup.skyzer.crew.CrewService;
import fr.eriniumgroup.skyzer.domain.net.DomainNetwork;
import fr.eriniumgroup.skyzer.domain.web.DomainScreen;
import fr.eriniumgroup.skyzer.domain.web.PlotScreen;
import fr.eriniumgroup.skyzer.essentials.player.PlayerLookup;
import fr.eriniumgroup.skyzer.protection.guard.DomainBypass;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiFunction;
import java.util.function.Function;

/** {@code /domain} et {@code /skz domain} (E8). Tout ce qui se règle à l'écran n'a pas de seconde commande. */
public final class DomainCommands {

    private static final SuggestionProvider<CommandSourceStack> ONLINE = (c, b) ->
            SharedSuggestionProvider.suggest(c.getSource().getOnlinePlayerNames(), b);
    private static final SuggestionProvider<CommandSourceStack> RANKS = (c, b) ->
            SharedSuggestionProvider.suggest(java.util.Arrays.stream(CrewRank.values()).map(CrewRank::id), b);
    private static final SuggestionProvider<CommandSourceStack> BACKUPS = (c, b) ->
            SharedSuggestionProvider.suggest(DomainService.get(c.getSource().getServer()).backups().keySet().stream().map(UUID::toString), b);

    private static final SuggestionProvider<CommandSourceStack> VISITS = (c, b) -> c.getSource().getEntity() instanceof ServerPlayer p
            ? SharedSuggestionProvider.suggest(DomainUpgrades.names(DomainUpgrades.visitable(DomainService.get(p.server), p)).keySet(), b) : b.buildFuture();

    private DomainCommands() {}

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("domain").requires(Perms.command("domain", true))
                .executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    DomainScreen.open(p, current(p));
                    return 1;
                })
                .then(Commands.literal("borders").executes(c -> {
                    DomainNetwork.toggleBorders(c.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(Commands.literal("leave").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    return answer(c, DomainExit.leave(p));
                }))
                .then(Commands.literal("info").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    Domain here = DomainIndex.at(p.level().dimension(), p.blockPosition());
                    if (here == null) {
                        return answer(c, DomainResult.fail("none_here"));
                    }
                    c.getSource().sendSuccess(() -> Texts.tr("domain.info", DomainService.title(here), here.size()), false);
                    return 1;
                }))
                .then(Commands.literal("plot").executes(c -> {
                    PlotScreen.open(c.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(Commands.literal("visit").then(Commands.argument("domain", StringArgumentType.greedyString()).suggests(VISITS).executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    return answer(c, DomainUpgrades.visit(DomainService.get(p.server), p, StringArgumentType.getString(c, "domain")));
                })))
                .then(Commands.literal("allow").then(Commands.argument("player", StringArgumentType.word()).suggests(ONLINE)
                        .executes(c -> grant(c, 0))
                        .then(Commands.argument("days", IntegerArgumentType.integer(1, 365)).executes(c -> grant(c, IntegerArgumentType.getInteger(c, "days"))))))
                .then(Commands.literal("revoke").then(Commands.argument("player", StringArgumentType.word()).executes(c -> onMine(c, (p, x) -> {
                    String name = StringArgumentType.getString(c, "player");
                    return x.grants().entrySet().stream().filter(g -> g.getValue().name().equalsIgnoreCase(name)).findFirst()
                            .map(g -> DomainService.get(p.server).revoke(p, x, g.getKey())).orElse(DomainResult.fail("unknown_player"));
                }))))
                .then(Commands.literal("name")
                        .executes(c -> onMine(c, (p, x) -> DomainService.get(p.server).rename(p, x, "")))
                        .then(Commands.argument("name", StringArgumentType.greedyString()).executes(c -> onMine(c, (p, x) ->
                                DomainService.get(p.server).rename(p, x, StringArgumentType.getString(c, "name"))))))
                .then(Commands.literal("give").then(Commands.argument("player", StringArgumentType.word()).suggests(ONLINE).executes(c -> onMine(c, (p, x) ->
                        PlayerLookup.resolve(p.server, StringArgumentType.getString(c, "player")).map(to -> DomainService.get(p.server).giveBack(p, x, to.getId()))
                                .orElse(DomainResult.fail("unknown_player"))))))
                .then(Commands.literal("lock").executes(c -> lock(c, p -> new Domain.Lock(p.getUUID(), p.getGameProfile().getName(), null)))
                        .then(Commands.literal("rank").then(Commands.argument("rank", StringArgumentType.word()).suggests(RANKS).executes(c -> lock(c, p -> {
                            CrewRank r = CrewRank.byId(StringArgumentType.getString(c, "rank"));
                            return r == null ? null : new Domain.Lock(null, "", r.id());
                        }))))
                        .then(Commands.literal("player").then(Commands.argument("player", StringArgumentType.word()).suggests(ONLINE).executes(c -> lock(c, p ->
                                PlayerLookup.resolve(p.server, StringArgumentType.getString(c, "player"))
                                        .map(to -> new Domain.Lock(to.getId(), to.getName(), null)).orElse(null)))))
                )
                .then(Commands.literal("unlock").executes(c -> onMine(c, (p, x) -> DomainService.get(p.server).setLock(p, x, container(p), null)))));
        staff(d);
    }

    /** Le Domaine sous les pieds s'il est à soi, sinon le premier des siens. */
    @Nullable
    public static Domain current(ServerPlayer p) {
        Domain here = DomainIndex.at(p.level().dimension(), p.blockPosition());
        List<Domain> homes = DomainService.get(p.server).homesOf(p.getUUID());
        return here != null && homes.contains(here) ? here : homes.isEmpty() ? null : homes.get(0);
    }

    private static int onMine(CommandContext<CommandSourceStack> c, BiFunction<ServerPlayer, Domain, DomainResult> action) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        Domain d = current(p);
        return answer(c, d == null ? DomainResult.fail("no_domain") : action.apply(p, d));
    }

    private static int grant(CommandContext<CommandSourceStack> c, int days) throws CommandSyntaxException {
        return onMine(c, (p, x) -> {
            Optional<GameProfile> to = PlayerLookup.resolve(p.server, StringArgumentType.getString(c, "player"));
            return to.map(g -> DomainService.get(p.server).grant(p, x, g.getId(), g.getName(), EnumSet.allOf(DomainAction.class), days))
                    .orElse(DomainResult.fail("unknown_player"));
        });
    }

    private static int lock(CommandContext<CommandSourceStack> c, Function<ServerPlayer, Domain.Lock> of) throws CommandSyntaxException {
        return onMine(c, (p, x) -> {
            Domain.Lock lock = of.apply(p);
            if (lock == null) {
                return DomainResult.fail("unknown_player");
            }
            List<BlockPos> at = container(p);
            return at.isEmpty() ? DomainResult.fail("look_at_container") : DomainService.get(p.server).setLock(p, x, at, lock);
        });
    }

    /** Conteneur regardé, et l'autre moitié d'un grand coffre. */
    public static List<BlockPos> container(ServerPlayer p) {
        List<BlockPos> l = new ArrayList<>();
        HitResult aim = p.pick(6, 1, false);
        if (aim.getType() == HitResult.Type.BLOCK) {
            BlockPos at = ((BlockHitResult) aim).getBlockPos();
            BlockState s = p.level().getBlockState(at);
            if (s.hasBlockEntity()) {
                l.add(at);
            }
            if (s.getBlock() instanceof ChestBlock && s.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
                l.add(at.relative(ChestBlock.getConnectedDirection(s)));
            }
        }
        return l;
    }

    private static int answer(CommandContext<CommandSourceStack> c, DomainResult r) {
        if (r.ok()) {
            c.getSource().sendSuccess(r::text, false);
            return 1;
        }
        c.getSource().sendFailure(r.text());
        return 0;
    }

    // ---------------------------------------------------------------- staff

    private static void staff(CommandDispatcher<CommandSourceStack> d) {
        d.register(SkzRoot.literal().then(Commands.literal("domain").requires(Perms.command("skz.domain", false))
                .then(Commands.literal("bypass").requires(s -> s.getEntity() instanceof ServerPlayer p && Perms.has(p, DomainPermissions.BYPASS, p.hasPermissions(2)))
                        .executes(c -> {
                            boolean on = DomainBypass.toggle(c.getSource().getPlayerOrException());
                            c.getSource().sendSuccess(() -> Texts.tr(on ? "domain.staff.bypass_on" : "domain.staff.bypass_off"), true);
                            return 1;
                        }))
                .then(Commands.literal("info").executes(c -> onHere(c, x -> {
                    DomainService s = DomainService.get(c.getSource().getServer());
                    c.getSource().sendSuccess(() -> DomainService.title(x), false);
                    c.getSource().sendSuccess(() -> Texts.tr("domain.staff.info", x.beacon().toShortString(), x.size(), s.maxChunks(x.owner()),
                            x.grants().size(), x.id().toString()), false);
                    return null;
                })))
                .then(Commands.literal("release").then(Commands.literal("confirm").executes(c -> onHere(c, x ->
                        DomainService.get(c.getSource().getServer()).staffRelease(x, c.getSource().getTextName())))))
                .then(Commands.literal("plot")
                        .then(Commands.literal("release").then(Commands.literal("confirm").executes(c -> onHere(c, x ->
                                DomainPlots.staffFree(DomainService.get(c.getSource().getServer()), x, x.plotAt(BlockPos.containing(c.getSource().getPosition())))))))
                        .then(Commands.literal("transfer").then(Commands.argument("player", StringArgumentType.word()).suggests(ONLINE).executes(c -> onHere(c, x ->
                                PlayerLookup.resolve(c.getSource().getServer(), StringArgumentType.getString(c, "player")).map(to -> DomainPlots.staffTransfer(
                                        DomainService.get(c.getSource().getServer()), x, x.plotAt(BlockPos.containing(c.getSource().getPosition())), to))
                                        .orElse(DomainResult.fail("unknown_player")))))))
                .then(Commands.literal("give").then(owner(c -> {
                    DomainResult r = owned(c).map(o -> DomainService.get(c.getSource().getServer()).staffGive(o, c.getSource().getLevel(),
                            BlockPos.containing(c.getSource().getPosition()))).orElse(DomainResult.fail("unknown_player"));
                    if (r.ok()) {
                        c.getSource().getLevel().setBlockAndUpdate(BlockPos.containing(c.getSource().getPosition()), DomainContent.BEACON.get().defaultBlockState());
                    }
                    return answer(c, r);
                })))
                .then(Commands.literal("transfer").then(owner(c -> onHere(c, x -> owned(c)
                        .map(o -> DomainService.get(c.getSource().getServer()).staffTransfer(x, o)).orElse(DomainResult.fail("unknown_player"))))))
                .then(Commands.literal("setlimit").then(Commands.argument("chunks", IntegerArgumentType.integer(-1, 100_000)).then(owner(c -> {
                    Optional<DomainOwner> o = owned(c);
                    o.ifPresent(x -> DomainService.get(c.getSource().getServer()).staffLimit(x, IntegerArgumentType.getInteger(c, "chunks")));
                    return answer(c, o.isPresent() ? DomainResult.ok("saved") : DomainResult.fail("unknown_player"));
                }))))
                .then(Commands.literal("restore").executes(c -> {
                    Map<UUID, String> l = DomainService.get(c.getSource().getServer()).backups();
                    c.getSource().sendSuccess(() -> Texts.tr("domain.staff.backups", l.size()), false);
                    l.forEach((id, text) -> c.getSource().sendSuccess(() -> net.minecraft.network.chat.Component.literal(id + "  " + text), false));
                    return l.size();
                }).then(Commands.argument("id", StringArgumentType.word()).suggests(BACKUPS).executes(c -> {
                    try {
                        return answer(c, DomainService.get(c.getSource().getServer()).staffRestore(UUID.fromString(StringArgumentType.getString(c, "id"))));
                    } catch (IllegalArgumentException e) {
                        return answer(c, DomainResult.fail("no_backup"));
                    }
                })))
                .then(Commands.literal("unlock").then(Commands.literal("confirm").executes(c -> {
                    DomainService.get(c.getSource().getServer()).staffUnlock();
                    return answer(c, DomainResult.ok("saved"));
                })))));
    }

    private static com.mojang.brigadier.builder.RequiredArgumentBuilder<CommandSourceStack, String> owner(com.mojang.brigadier.Command<CommandSourceStack> run) {
        return Commands.argument("owner", StringArgumentType.string()).suggests(ONLINE).executes(run);
    }

    /** Un joueur, ou un Équipage écrit {@code "#sigle"}. */
    private static Optional<DomainOwner> owned(CommandContext<CommandSourceStack> c) {
        String text = StringArgumentType.getString(c, "owner");
        return text.startsWith("#") ? CrewService.get(c.getSource().getServer()).byName(text.substring(1)).map(Crew::id).map(DomainOwner::crew)
                : PlayerLookup.resolve(c.getSource().getServer(), text).map(GameProfile::getId).map(DomainOwner::player);
    }

    private static int onHere(CommandContext<CommandSourceStack> c, Function<Domain, DomainResult> action) {
        Domain d = DomainIndex.at(c.getSource().getLevel().dimension(), BlockPos.containing(c.getSource().getPosition()));
        DomainResult r = d == null ? DomainResult.fail("none_here") : action.apply(d);
        return r == null ? 1 : answer(c, r);
    }
}
