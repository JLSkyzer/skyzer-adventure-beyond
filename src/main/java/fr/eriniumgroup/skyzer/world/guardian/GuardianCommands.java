package fr.eriniumgroup.skyzer.world.guardian;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import fr.eriniumgroup.skyzer.core.command.SkzRoot;
import fr.eriniumgroup.skyzer.core.permission.Perms;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.world.guardian.arena.ArenaCoreBlockEntity;
import fr.eriniumgroup.skyzer.world.guardian.arena.ArenaRegistry;
import fr.eriniumgroup.skyzer.world.guardian.arena.ArenaState;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import java.util.List;

/** {@code /skz guardian list|reset <pos>|rearm <pos>} (staff). */
public final class GuardianCommands {

    private static final int MAX_LISTED = 50;

    private GuardianCommands() {}

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(SkzRoot.literal().then(Commands.literal("guardian").requires(Perms.command("skz.guardian", false))
                .then(Commands.literal("list").executes(c -> list(c.getSource())))
                .then(Commands.literal("reset").then(Commands.argument("pos", BlockPosArgument.blockPos())
                        .executes(c -> change(c, false))))
                .then(Commands.literal("rearm").then(Commands.argument("pos", BlockPosArgument.blockPos())
                        .executes(c -> change(c, true))))));
    }

    private static int list(CommandSourceStack src) {
        List<ArenaRegistry.ArenaInfo> all = ArenaRegistry.get(src.getServer()).all();
        long now = src.getServer().overworld().getGameTime();
        all.stream().limit(MAX_LISTED).forEach(a -> {
            long seconds = a.state() == ArenaState.COOLDOWN ? Math.max(0, a.cooldownUntil() - now) / 20 : 0;
            src.sendSuccess(() -> Texts.tr("guardian.command.entry", a.order().id(), a.dim().location().toString(),
                    a.pos().toShortString(), Texts.tr("guardian.command.state." + a.state().name().toLowerCase(java.util.Locale.ROOT)),
                    seconds), false);
        });
        src.sendSuccess(() -> Texts.tr("guardian.command.total", all.size()), false);
        return all.size();
    }

    /** {@code rearm} met fin au délai ; {@code reset} retire en plus le Gardien en combat, sans butin. */
    private static int change(CommandContext<CommandSourceStack> c, boolean rearmOnly) throws CommandSyntaxException {
        CommandSourceStack src = c.getSource();
        ServerLevel level = src.getLevel();
        BlockPos pos = BlockPosArgument.getBlockPos(c, "pos");
        ArenaRegistry registry = ArenaRegistry.get(src.getServer());
        ArenaRegistry.ArenaInfo info = registry.get(level.dimension(), pos).orElse(null);
        if (info == null || rearmOnly && info.state() != ArenaState.COOLDOWN) {
            src.sendFailure(Texts.tr(info == null ? "guardian.command.unknown" : "guardian.command.not_cooling"));
            return 0;
        }
        // jamais de chargement forcé : un chunk déchargé n'a ni Gardien ni combat
        if (level.hasChunkAt(pos) && level.getBlockEntity(pos) instanceof ArenaCoreBlockEntity core) {
            core.reset();
        } else {
            registry.setState(level.dimension(), pos, ArenaState.READY, 0);
        }
        src.sendSuccess(() -> Texts.tr(rearmOnly ? "guardian.command.rearmed" : "guardian.command.reset"), true);
        return 1;
    }
}
