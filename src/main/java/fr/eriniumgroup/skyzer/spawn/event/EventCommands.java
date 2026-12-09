package fr.eriniumgroup.skyzer.spawn.event;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import fr.eriniumgroup.skyzer.core.command.SkzRoot;
import fr.eriniumgroup.skyzer.core.permission.Perms;
import fr.eriniumgroup.skyzer.core.text.Formats;
import fr.eriniumgroup.skyzer.core.text.Texts;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.server.level.ServerLevel;

/** {@code /skz event start <id>} et {@code /skz event list}. */
public final class EventCommands {

    private EventCommands() {}

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(SkzRoot.literal().then(Commands.literal("event").requires(Perms.command("skz.event", false))
                .then(Commands.literal("list").executes(c -> list(c.getSource())))
                .then(Commands.literal("start").then(Commands.argument("id", net.minecraft.commands.arguments.ResourceLocationArgument.id())
                        .suggests((c, b) -> SharedSuggestionProvider.suggest(WorldEventRegistry.ids(), b))
                        .executes(c -> start(c.getSource(), net.minecraft.commands.arguments.ResourceLocationArgument.getId(c, "id").toString()))))));
    }

    static int list(CommandSourceStack src) {
        var statuses = WorldEventRegistry.statuses(src.getServer());
        if (statuses.isEmpty()) {
            src.sendSuccess(() -> Texts.tr("event.none"), false);
            return 0;
        }
        for (WorldEventStatus s : statuses) {
            src.sendSuccess(() -> Texts.tr("event.line", s.id(), s.dimension(), s.state().name(),
                    s.ticksUntilStart() > 0 ? Formats.duration(s.ticksUntilStart() * 50) : Texts.tr("event.no_schedule")), false);
        }
        return statuses.size();
    }

    static int start(CommandSourceStack src, String id) {
        var type = WorldEventRegistry.get(id);
        if (type.isEmpty()) {
            src.sendFailure(Texts.tr("event.unknown", id));
            return 0;
        }
        ServerLevel level = src.getServer().getLevel(type.get().dimension());
        if (level == null) {
            src.sendFailure(Texts.tr("event.no_dimension", type.get().dimension().location().toString()));
            return 0;
        }
        if (type.get().running()) {
            src.sendFailure(Texts.tr("event.already_running", id));
            return 0;
        }
        type.get().start(level);
        src.sendSuccess(() -> Texts.tr("event.started", id), true);
        return 1;
    }
}
