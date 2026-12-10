package fr.eriniumgroup.skyzer.world.miniboss;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import fr.eriniumgroup.skyzer.core.command.SkzRoot;
import fr.eriniumgroup.skyzer.core.permission.Perms;
import fr.eriniumgroup.skyzer.core.text.Texts;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;

import java.util.Arrays;
import java.util.List;

/** {@code /skz miniboss list|spawn <type>|clear} (staff). {@code spawn} ignore l'interrupteur : il sert aux essais. */
public final class MiniBossCommands {

    private MiniBossCommands() {}

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(SkzRoot.literal().then(Commands.literal("miniboss").requires(Perms.command("skz.miniboss", false))
                .then(Commands.literal("list").executes(c -> list(c.getSource())))
                .then(Commands.literal("spawn").then(Commands.argument("type", StringArgumentType.word())
                        .suggests((c, b) -> SharedSuggestionProvider.suggest(
                                Arrays.stream(MiniBossKind.values()).map(MiniBossKind::id), b))
                        .executes(MiniBossCommands::spawn)))
                .then(Commands.literal("clear").executes(c -> clear(c.getSource())))));
    }

    private static int list(CommandSourceStack src) {
        List<MiniBossRegistry.Active> all = MiniBossRegistry.get(src.getServer()).active();
        for (MiniBossRegistry.Active a : all) {
            src.sendSuccess(() -> Texts.tr("miniboss.command.entry", Component.translatable("entity.skyzer_beyond." + a.kind().id()),
                    a.dim().location().toString(), a.pos().toShortString()), false);
        }
        src.sendSuccess(() -> Texts.tr("miniboss.command.total", all.size()), false);
        return all.size();
    }

    private static int spawn(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        CommandSourceStack src = c.getSource();
        MiniBossKind kind = MiniBossKind.byId(StringArgumentType.getString(c, "type"));
        if (kind == null) {
            src.sendFailure(Texts.tr("miniboss.command.unknown"));
            return 0;
        }
        BlockPos at = BlockPos.containing(src.getPosition());
        if (MiniBossDirector.spawn(src.getLevel(), at, kind) == null) {
            src.sendFailure(Texts.tr("miniboss.command.refused"));
            return 0;
        }
        src.sendSuccess(() -> Texts.tr("miniboss.command.spawned", Component.translatable("entity.skyzer_beyond." + kind.id())), true);
        return 1;
    }

    /** Retire tous les mini-boss, sans butin ; les déchargés seront refusés à leur rechargement. */
    private static int clear(CommandSourceStack src) {
        MinecraftServer server = src.getServer();
        MiniBossRegistry registry = MiniBossRegistry.get(server);
        List<MiniBossRegistry.Active> all = registry.active();
        for (MiniBossRegistry.Active a : all) {
            ServerLevel level = server.getLevel(a.dim());
            Entity entity = level == null ? null : level.getEntity(a.entity());
            registry.remove(a.entity());
            if (entity != null) {
                entity.discard();
            }
        }
        src.sendSuccess(() -> Texts.tr("miniboss.command.cleared", all.size()), true);
        return all.size();
    }
}
