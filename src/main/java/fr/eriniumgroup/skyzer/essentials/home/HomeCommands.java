package fr.eriniumgroup.skyzer.essentials.home;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.core.permission.Perms;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.essentials.EssentialsPermissions;
import fr.eriniumgroup.skyzer.essentials.teleport.TeleportService;
import fr.eriniumgroup.skyzer.essentials.teleport.TeleportTarget;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/** {@code /home}, {@code /sethome}, {@code /delhome}, {@code /homes}. */
public final class HomeCommands {

    private static final Pattern NAME = Pattern.compile("[a-z0-9_]{1,16}");
    private static final String DEFAULT = "home";

    private HomeCommands() {}

    private static java.util.concurrent.CompletableFuture<com.mojang.brigadier.suggestion.Suggestions> suggest(
            CommandContext<CommandSourceStack> c, com.mojang.brigadier.suggestion.SuggestionsBuilder b) {
        if (c.getSource().getEntity() instanceof ServerPlayer p) {
            return SharedSuggestionProvider.suggest(HomeData.get(p.server).homes(p.getUUID()).stream().map(Home::name), b);
        }
        return b.buildFuture();
    }

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("home").requires(Perms.command("home", true))
                .executes(c -> home(c, null))
                .then(Commands.argument("name", StringArgumentType.word()).suggests(HomeCommands::suggest)
                        .executes(c -> home(c, StringArgumentType.getString(c, "name")))));
        d.register(Commands.literal("sethome").requires(Perms.command("sethome", true))
                .executes(c -> setHome(c, DEFAULT))
                .then(Commands.argument("name", StringArgumentType.word()).executes(c -> setHome(c, StringArgumentType.getString(c, "name")))));
        d.register(Commands.literal("delhome").requires(Perms.command("delhome", true))
                .then(Commands.argument("name", StringArgumentType.word()).suggests(HomeCommands::suggest)
                        .executes(c -> delHome(c, StringArgumentType.getString(c, "name")))));
        d.register(Commands.literal("homes").requires(Perms.command("homes", true)).executes(HomeCommands::list));
    }

    private static int home(CommandContext<CommandSourceStack> c, String name) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        if (!Guard.realPlayer(p)) {
            return 0;
        }
        List<Home> all = HomeData.get(p.server).homes(p.getUUID());
        Optional<Home> h;
        if (name == null) {
            h = all.size() == 1 ? Optional.of(all.get(0)) : HomeData.get(p.server).get(p.getUUID(), DEFAULT);
            if (h.isEmpty()) {
                c.getSource().sendFailure(Texts.tr(all.isEmpty() ? "essentials.home.none" : "essentials.home.choose"));
                return 0;
            }
        } else {
            h = HomeData.get(p.server).get(p.getUUID(), name);
            if (h.isEmpty()) {
                c.getSource().sendFailure(Texts.tr("essentials.home.unknown", name));
                return 0;
            }
        }
        if (p.server.getLevel(h.get().target().dim()) == null) {
            c.getSource().sendFailure(Texts.tr("essentials.home.world_missing", h.get().name()));
            return 0;
        }
        return TeleportService.start(p, h.get().target(), "home", true) ? 1 : 0;
    }

    private static int setHome(CommandContext<CommandSourceStack> c, String name) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        if (!Guard.realPlayer(p)) {
            return 0;
        }
        if (!NAME.matcher(name).matches()) {
            c.getSource().sendFailure(Texts.tr("essentials.home.bad_name"));
            return 0;
        }
        int max = Perms.get(p, EssentialsPermissions.HOME_MAX);
        HomeData.SetResult r = HomeData.get(p.server).set(p.getUUID(), new Home(name, TeleportTarget.of(p)), max);
        switch (r) {
            case LIMIT -> c.getSource().sendFailure(Texts.tr("essentials.home.limit", max));
            case CREATED -> c.getSource().sendSuccess(() -> Texts.tr("essentials.home.created", name), false);
            case REPLACED -> c.getSource().sendSuccess(() -> Texts.tr("essentials.home.replaced", name), false);
        }
        return r == HomeData.SetResult.LIMIT ? 0 : 1;
    }

    private static int delHome(CommandContext<CommandSourceStack> c, String name) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        if (HomeData.get(p.server).delete(p.getUUID(), name)) {
            c.getSource().sendSuccess(() -> Texts.tr("essentials.home.deleted", name), false);
            return 1;
        }
        c.getSource().sendFailure(Texts.tr("essentials.home.unknown", name));
        return 0;
    }

    private static int list(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        List<Home> all = HomeData.get(p.server).homes(p.getUUID());
        int max = Perms.get(p, EssentialsPermissions.HOME_MAX);
        if (all.isEmpty()) {
            c.getSource().sendSuccess(() -> Texts.tr("essentials.home.none"), false);
            return 0;
        }
        MutableComponent line = Texts.tr("essentials.home.list", all.size(), max);
        for (Home h : all) {
            line.append(Component.literal(" "));
            line.append(Component.literal("[" + h.name() + "]").withStyle(s -> s.withColor(net.minecraft.ChatFormatting.AQUA)
                    .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/home " + h.name()))));
        }
        c.getSource().sendSuccess(() -> line, false);
        return all.size();
    }
}
