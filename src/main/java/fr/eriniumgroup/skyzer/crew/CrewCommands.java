package fr.eriniumgroup.skyzer.crew;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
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

/** {@code /equipage} ({@code /crew}), {@code /c} et {@code /skz crew}. Toute décision est prise par {@link CrewService}. */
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

    private CrewCommands() {}

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(tree("equipage"));
        d.register(tree("crew"));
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
        staff(d);
    }

    private static LiteralArgumentBuilder<CommandSourceStack> tree(String root) {
        return Commands.literal(root).requires(Perms.command("equipage", true))
                .executes(c -> {
                    CrewScreen.open(c.getSource().getPlayerOrException());
                    return 1;
                })
                .then(Commands.literal("creer").then(Commands.argument("sigle", StringArgumentType.word())
                        .then(Commands.argument("nom", StringArgumentType.greedyString()).executes(c -> {
                            ServerPlayer p = c.getSource().getPlayerOrException();
                            return answer(c, CrewService.get(p.server).found(p, StringArgumentType.getString(c, "nom"),
                                    StringArgumentType.getString(c, "sigle"), Crest.DEFAULT));
                        }))))
                .then(Commands.literal("inviter").then(Commands.argument("joueur", StringArgumentType.word()).suggests(ONLINE)
                        .executes(c -> {
                            ServerPlayer p = c.getSource().getPlayerOrException();
                            Optional<GameProfile> to = PlayerLookup.resolve(p.server, StringArgumentType.getString(c, "joueur"));
                            return answer(c, to.isEmpty() ? CrewResult.fail("unknown_player")
                                    : CrewService.get(p.server).invite(p, to.get().getId(), to.get().getName()));
                        })))
                .then(Commands.literal("rejoindre").then(Commands.argument("nom", StringArgumentType.greedyString()).suggests(INVITING)
                        .executes(c -> {
                            ServerPlayer p = c.getSource().getPlayerOrException();
                            CrewService s = CrewService.get(p.server);
                            return answer(c, s.byName(StringArgumentType.getString(c, "nom")).map(crew -> s.join(p, crew.id()))
                                    .orElse(CrewResult.fail("unknown_crew")));
                        })))
                .then(Commands.literal("quitter").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    return answer(c, CrewService.get(p.server).leave(p));
                }))
                .then(onMember("exclure", (p, id) -> CrewService.get(p.server).kick(p, id)))
                .then(onMember("transmettre", (p, id) -> CrewService.get(p.server).transfer(p, id)))
                .then(Commands.literal("dissoudre").then(Commands.argument("nom", StringArgumentType.greedyString()).executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    return answer(c, CrewService.get(p.server).dissolve(p, StringArgumentType.getString(c, "nom")));
                })));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> onMember(String name, BiFunction<ServerPlayer, UUID, CrewResult> action) {
        return Commands.literal(name).then(Commands.argument("joueur", StringArgumentType.word()).suggests(MEMBERS).executes(c -> {
            ServerPlayer p = c.getSource().getPlayerOrException();
            Optional<CrewMember> m = CrewService.get(p.server).of(p.getUUID())
                    .flatMap(crew -> member(crew, StringArgumentType.getString(c, "joueur")));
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
                .then(Commands.literal("rename").then(crewArg().then(Commands.argument("sigle", StringArgumentType.word())
                        .then(Commands.argument("nom", StringArgumentType.greedyString()).executes(c -> onCrew(c, crew ->
                                CrewService.get(c.getSource().getServer()).staffRename(crew, StringArgumentType.getString(c, "nom"),
                                        StringArgumentType.getString(c, "sigle"))))))))
                .then(Commands.literal("transfer").then(crewArg().then(Commands.argument("joueur", StringArgumentType.word())
                        .executes(c -> onCrew(c, crew -> member(crew, StringArgumentType.getString(c, "joueur"))
                                .map(m -> CrewService.get(c.getSource().getServer()).staffTransfer(crew, m.id()))
                                .orElse(CrewResult.fail("unknown_member")))))))
                .then(Commands.literal("dissolve").then(crewArg().then(Commands.literal("confirm")
                        .executes(c -> onCrew(c, crew -> CrewService.get(c.getSource().getServer()).staffDissolve(crew))))))));
    }

    /** Sigle, ou nom entre guillemets. */
    private static com.mojang.brigadier.builder.RequiredArgumentBuilder<CommandSourceStack, String> crewArg() {
        return Commands.argument("equipage", StringArgumentType.string()).suggests(TAGS);
    }

    private static int onCrew(CommandContext<CommandSourceStack> c, Function<Crew, CrewResult> action) throws CommandSyntaxException {
        Optional<Crew> crew = CrewService.get(c.getSource().getServer()).byName(StringArgumentType.getString(c, "equipage"));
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
