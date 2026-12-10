package fr.eriniumgroup.skyzer.space.city;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import fr.eriniumgroup.skyzer.core.command.SkzRoot;
import fr.eriniumgroup.skyzer.core.permission.Perms;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.space.city.bridge.BridgeService;
import fr.eriniumgroup.skyzer.space.city.layout.CityLayout;
import fr.eriniumgroup.skyzer.space.city.quarter.Quarter;
import fr.eriniumgroup.skyzer.space.city.quarter.QuarterProgress;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.server.level.ServerPlayer;

import java.util.Arrays;

import static net.minecraft.commands.SharedSuggestionProvider.suggest;

/** {@code /skz city …} (staff, nœud {@code skz.city}). */
public final class CityCommands {

    private CityCommands() {}

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(SkzRoot.literal().then(Commands.literal("city").requires(Perms.command("skz.city", false))
                .then(Commands.literal("bridge")
                        .then(Commands.literal("light").then(bridgeArg().executes(c -> bridge(c, true))))
                        .then(Commands.literal("reset").then(bridgeArg().executes(c -> bridge(c, false)))))
                .then(Commands.literal("quarter").then(Commands.literal("reset")
                        .then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.argument("quarter", StringArgumentType.word())
                                        .suggests((c, b) -> suggest(Arrays.stream(Quarter.values()).map(Quarter::id), b))
                                        .executes(CityCommands::resetQuarter)))))
                .then(Commands.literal("boss").then(Commands.literal("reset")
                        .then(Commands.argument("player", EntityArgument.player()).executes(CityCommands::resetBoss))))
                .then(Commands.literal("progress")
                        .then(Commands.argument("player", EntityArgument.player()).executes(CityCommands::progress)))));
    }

    private static com.mojang.brigadier.builder.RequiredArgumentBuilder<CommandSourceStack, String> bridgeArg() {
        return Commands.argument("id", StringArgumentType.word())
                .suggests((c, b) -> suggest(CityLayout.BRIDGES.stream().map(s -> s.id()), b));
    }

    private static int bridge(CommandContext<CommandSourceStack> c, boolean light) {
        String id = StringArgumentType.getString(c, "id");
        if (CityLayout.bridge(id).isEmpty()) {
            c.getSource().sendFailure(Texts.tr("city.command.unknown", id));
            return 0;
        }
        if (light) {
            BridgeService.light(c.getSource().getServer(), id);
        } else {
            BridgeService.unlight(c.getSource().getServer(), id);
        }
        c.getSource().sendSuccess(() -> Texts.tr(light ? "city.command.lit" : "city.command.unlit", id), true);
        return 1;
    }

    private static int resetQuarter(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = EntityArgument.getPlayer(c, "player");
        Quarter q = Quarter.byId(StringArgumentType.getString(c, "quarter"));
        if (q == null) {
            c.getSource().sendFailure(Texts.tr("city.command.unknown", StringArgumentType.getString(c, "quarter")));
            return 0;
        }
        QuarterProgress.get(p.server).resetQuarter(p.getUUID(), q);
        c.getSource().sendSuccess(() -> Texts.tr("city.command.reset", p.getDisplayName()), true);
        return 1;
    }

    private static int resetBoss(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = EntityArgument.getPlayer(c, "player");
        QuarterProgress.get(p.server).resetBoss(p.getUUID());
        c.getSource().sendSuccess(() -> Texts.tr("city.command.reset", p.getDisplayName()), true);
        return 1;
    }

    private static int progress(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = EntityArgument.getPlayer(c, "player");
        QuarterProgress.Entry e = QuarterProgress.get(p.server).peek(p.getUUID());
        String done = e.everDone.stream().map(Quarter::id).reduce((a, b) -> a + ", " + b).orElse("-");
        c.getSource().sendSuccess(() -> Texts.tr("city.command.progress", p.getDisplayName(), done, e.bossDefeats), false);
        return 1;
    }
}
