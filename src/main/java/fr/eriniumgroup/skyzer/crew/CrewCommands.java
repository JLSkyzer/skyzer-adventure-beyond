package fr.eriniumgroup.skyzer.crew;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import fr.eriniumgroup.skyzer.crew.crest.CrestLibrary;
import fr.eriniumgroup.skyzer.crew.crest.CrestNet;
import fr.eriniumgroup.skyzer.core.command.SkzRoot;
import fr.eriniumgroup.skyzer.core.permission.Perms;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.crew.web.CrewScreen;
import fr.eriniumgroup.skyzer.economy.Money;
import fr.eriniumgroup.skyzer.essentials.player.PlayerLookup;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiFunction;
import java.util.function.Function;

/** {@code /crew}, {@code /c} et {@code /skz crew}. Toute décision est prise par {@link CrewService}. */
public final class CrewCommands {

    private static final SuggestionProvider<CommandSourceStack> ONLINE =
            (c, b) -> SharedSuggestionProvider.suggest(c.getSource().getOnlinePlayerNames(), b);
    private static final SuggestionProvider<CommandSourceStack> MEMBERS = (c, b) -> {
        ServerPlayer p = c.getSource().getPlayer();
        return SharedSuggestionProvider.suggest(p == null ? List.<String>of() : CrewService.get(p.server).of(p.getUUID())
                .map(crew -> crew.members().stream().map(CrewMember::name).toList()).orElse(List.of()), b);
    };
    private static final SuggestionProvider<CommandSourceStack> INVITING = (c, b) -> {
        ServerPlayer p = c.getSource().getPlayer();
        return SharedSuggestionProvider.suggest(p == null ? List.<String>of()
                : CrewService.get(p.server).invitesFor(p.getUUID()).stream().map(Crew::name).toList(), b);
    };
    private static final SuggestionProvider<CommandSourceStack> TAGS = (c, b) ->
            SharedSuggestionProvider.suggest(CrewService.get(c.getSource().getServer()).all().stream().map(Crew::tag), b);

    private static final int LOG_LINES = 20;

    private CrewCommands() {}

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(tree());
        d.register(Commands.literal("c").requires(Perms.command("c", true))
                .executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    if (CrewIndex.crewOf(p.getUUID()) == null) {
                        return answer(c, CrewResult.fail("no_crew"));
                    }
                    boolean on = CrewChat.toggle(p);
                    c.getSource().sendSuccess(() -> Texts.tr(on ? "crew.notice.chat_on" : "crew.notice.chat_off"), false);
                    return 1;
                })
                .then(Commands.argument("message", StringArgumentType.greedyString()).executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    if (CrewIndex.crewOf(p.getUUID()) == null) {
                        return answer(c, CrewResult.fail("no_crew"));
                    }
                    return CrewChat.send(p, StringArgumentType.getString(c, "message")) ? 1 : 0;
                })));
        d.register(Commands.literal("ca").requires(Perms.command("ca", true))
                .then(Commands.argument("message", StringArgumentType.greedyString()).executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    Crew crew = CrewService.get(p.server).of(p.getUUID()).orElse(null);
                    if (crew == null || crew.allies().isEmpty()) {
                        return answer(c, CrewResult.fail(crew == null ? "no_crew" : "no_ally"));
                    }
                    return CrewChat.sendAllies(p, StringArgumentType.getString(c, "message")) ? 1 : 0;
                })));
        staff(d);
    }

    private static LiteralArgumentBuilder<CommandSourceStack> tree() {
        return Commands.literal("crew").requires(Perms.command("crew", true))
                .executes(c -> {
                    CrewScreen.open(c.getSource().getPlayerOrException());
                    return 1;
                })
                .then(Commands.literal("create").then(Commands.argument("tag", StringArgumentType.word())
                        .then(Commands.argument("name", StringArgumentType.greedyString()).executes(c -> {
                            ServerPlayer p = c.getSource().getPlayerOrException();
                            return answer(c, CrewService.get(p.server).found(p, StringArgumentType.getString(c, "name"),
                                    StringArgumentType.getString(c, "tag"), Crest.DEFAULT));
                        }))))
                .then(Commands.literal("invite").then(Commands.argument("player", StringArgumentType.word()).suggests(ONLINE)
                        .executes(c -> {
                            ServerPlayer p = c.getSource().getPlayerOrException();
                            Optional<GameProfile> to = PlayerLookup.resolve(p.server, StringArgumentType.getString(c, "player"));
                            return answer(c, to.isEmpty() ? CrewResult.fail("unknown_player")
                                    : CrewService.get(p.server).invite(p, to.get().getId(), to.get().getName()));
                        })))
                .then(Commands.literal("join").then(Commands.argument("name", StringArgumentType.greedyString()).suggests(INVITING)
                        .executes(c -> {
                            ServerPlayer p = c.getSource().getPlayerOrException();
                            CrewService s = CrewService.get(p.server);
                            return answer(c, s.byName(StringArgumentType.getString(c, "name")).map(crew -> s.join(p, crew.id()))
                                    .orElse(CrewResult.fail("unknown_crew")));
                        })))
                .then(Commands.literal("leave").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    return answer(c, CrewService.get(p.server).leave(p));
                }))
                .then(onMember("kick", (p, id) -> CrewService.get(p.server).kick(p, id)))
                .then(onMember("transfer", (p, id) -> CrewService.get(p.server).transfer(p, id)))
                .then(Commands.literal("disband").then(Commands.argument("name", StringArgumentType.greedyString()).executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    return answer(c, CrewService.get(p.server).dissolve(p, StringArgumentType.getString(c, "name")));
                })));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> onMember(String name, BiFunction<ServerPlayer, UUID, CrewResult> action) {
        return Commands.literal(name).then(Commands.argument("player", StringArgumentType.word()).suggests(MEMBERS).executes(c -> {
            ServerPlayer p = c.getSource().getPlayerOrException();
            Optional<CrewMember> m = CrewService.get(p.server).of(p.getUUID())
                    .flatMap(crew -> member(crew, StringArgumentType.getString(c, "player")));
            return answer(c, m.isEmpty() ? CrewResult.fail("unknown_member") : action.apply(p, m.get().id()));
        }));
    }

    static Optional<CrewMember> member(Crew crew, String name) {
        return crew.members().stream().filter(m -> m.name().equalsIgnoreCase(name)).findFirst();
    }

    private static int answer(CommandContext<CommandSourceStack> c, CrewResult r) {
        if (r.ok()) {
            c.getSource().sendSuccess(r::text, false);
            return 1;
        }
        c.getSource().sendFailure(r.text());
        return 0;
    }

    // ---------------------------------------------------------------- staff

    private static void staff(CommandDispatcher<CommandSourceStack> d) {
        d.register(SkzRoot.literal().then(Commands.literal("crew").requires(Perms.command("skz.crew", false))
                .then(Commands.literal("info").then(crewArg().executes(c -> onCrew(c, crew -> {
                    CrewService s = CrewService.get(c.getSource().getServer());
                    c.getSource().sendSuccess(() -> Texts.tr("crew.staff.info", crew.name(), crew.tag(), crew.captain().name(),
                            crew.members().size(), Money.format(s.vault(crew), Locale.FRANCE), crew.id().toString()), false);
                    String names = String.join(", ", crew.members().stream().map(m -> m.name() + " (" + m.rank().id() + ")").toList());
                    c.getSource().sendSuccess(() -> Texts.tr("crew.staff.members", names), false);
                    return null;
                }))))
                .then(Commands.literal("log").then(crewArg().executes(c -> log(c, ""))
                        .then(Commands.argument("text", StringArgumentType.greedyString()).executes(c -> log(c, StringArgumentType.getString(c, "text"))))))
                .then(Commands.literal("rename").then(crewArg().then(Commands.argument("tag", StringArgumentType.word())
                        .then(Commands.argument("name", StringArgumentType.greedyString()).executes(c -> onCrew(c, crew ->
                                CrewService.get(c.getSource().getServer()).staffRename(crew, StringArgumentType.getString(c, "name"),
                                        StringArgumentType.getString(c, "tag"))))))))
                .then(Commands.literal("transfer").then(crewArg().then(Commands.argument("player", StringArgumentType.word())
                        .executes(c -> onCrew(c, crew -> member(crew, StringArgumentType.getString(c, "player"))
                                .map(m -> CrewService.get(c.getSource().getServer()).staffTransfer(crew, m.id()))
                                .orElse(CrewResult.fail("unknown_member")))))))
                .then(Commands.literal("crests").then(Commands.literal("reload").executes(c -> {
                    var refused = CrestLibrary.SERVER.reload();
                    CrestNet.sendAll(c.getSource().getServer());
                    c.getSource().sendSuccess(() -> Texts.tr("crew.staff.crests", CrestLibrary.SERVER.added().size()), true);
                    refused.forEach(r -> c.getSource().sendFailure(Texts.tr("crew.staff.crest_refused", r)));
                    return 1;
                })))
                .then(Commands.literal("disband").then(crewArg().then(Commands.literal("confirm")
                        .executes(c -> onCrew(c, crew -> CrewService.get(c.getSource().getServer()).staffDissolve(crew))))))));
    }

    /** Dernières actions de l'Équipage, ou celles qui contiennent ce texte. */
    private static int log(CommandContext<CommandSourceStack> c, String text) throws CommandSyntaxException {
        return onCrew(c, crew -> {
            String find = text.toLowerCase(Locale.ROOT);
            List<Crew.Act> found = crew.acts().stream().filter(a -> (a.who() + " " + a.kind() + " " + String.join(" ", a.with()) + " " + a.text().getString())
                    .toLowerCase(Locale.ROOT).contains(find)).limit(LOG_LINES).toList();
            c.getSource().sendSuccess(() -> Texts.tr("crew.staff.log", crew.name(), found.size()), false);
            var day = new java.text.SimpleDateFormat("dd/MM HH:mm", Locale.ROOT);
            found.forEach(a -> c.getSource().sendSuccess(() -> Texts.tr("crew.staff.log_line", day.format(a.time()), a.who(), a.text()), false));
            return null;
        });
    }

    /** Sigle, ou nom entre guillemets. */
    private static com.mojang.brigadier.builder.RequiredArgumentBuilder<CommandSourceStack, String> crewArg() {
        return Commands.argument("crew", StringArgumentType.string()).suggests(TAGS);
    }

    private static int onCrew(CommandContext<CommandSourceStack> c, Function<Crew, CrewResult> action) throws CommandSyntaxException {
        Optional<Crew> crew = CrewService.get(c.getSource().getServer()).byName(StringArgumentType.getString(c, "crew"));
        CrewResult r = crew.isEmpty() ? CrewResult.fail("unknown_crew") : action.apply(crew.get());
        if (r == null) {
            return 1;
        }
        if (r.ok()) {
            c.getSource().sendSuccess(r::text, true);
            return 1;
        }
        return answer(c, r);
    }
}
