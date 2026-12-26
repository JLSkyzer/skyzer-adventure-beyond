package fr.eriniumgroup.skyzer.schem;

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
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** {@code /skz schem place <nom> <x y z> [rotation] [miroir]} et {@code /skz schem reload}. */
public final class SchemCommands {

    private static final List<String> ROTATIONS = List.of("none", "cw90", "cw180", "ccw90");
    private static final List<String> MIRRORS = List.of("none", "left_right", "front_back");

    private SchemCommands() {}

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(SkzRoot.literal().then(Commands.literal("schem").requires(Perms.command("skz.schem", false))
                .then(Commands.literal("reload").executes(c -> {
                    SchemLibrary.reload();
                    c.getSource().sendSuccess(() -> Texts.tr("schem.reloaded"), true);
                    return 1;
                }))
                .then(Commands.literal("place")
                        .then(Commands.argument("name", net.minecraft.commands.arguments.ResourceLocationArgument.id())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(SchemLibrary.names(), b))
                                .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                        .executes(c -> place(c, "none", "none"))
                                        .then(Commands.argument("rotation", StringArgumentType.word())
                                                .suggests((c, b) -> SharedSuggestionProvider.suggest(ROTATIONS, b))
                                                .executes(c -> place(c, StringArgumentType.getString(c, "rotation"), "none"))
                                                .then(Commands.argument("mirror", StringArgumentType.word())
                                                        .suggests((c, b) -> SharedSuggestionProvider.suggest(MIRRORS, b))
                                                        .executes(c -> place(c, StringArgumentType.getString(c, "rotation"),
                                                                StringArgumentType.getString(c, "mirror"))))))))));
    }

    private static Optional<Rotation> rotation(String s) {
        return switch (s.toLowerCase(Locale.ROOT)) {
            case "none" -> Optional.of(Rotation.NONE);
            case "cw90" -> Optional.of(Rotation.CLOCKWISE_90);
            case "cw180" -> Optional.of(Rotation.CLOCKWISE_180);
            case "ccw90" -> Optional.of(Rotation.COUNTERCLOCKWISE_90);
            default -> Optional.empty();
        };
    }

    private static Optional<Mirror> mirror(String s) {
        return switch (s.toLowerCase(Locale.ROOT)) {
            case "none" -> Optional.of(Mirror.NONE);
            case "left_right" -> Optional.of(Mirror.LEFT_RIGHT);
            case "front_back" -> Optional.of(Mirror.FRONT_BACK);
            default -> Optional.empty();
        };
    }

    private static int place(CommandContext<CommandSourceStack> c, String rot, String mir) throws CommandSyntaxException {
        CommandSourceStack src = c.getSource();
        String name = net.minecraft.commands.arguments.ResourceLocationArgument.getId(c, "name").getPath();
        if (!SchemLibrary.validName(name)) {
            src.sendFailure(Texts.tr("schem.invalid", name));
            return 0;
        }
        Optional<SchemFile> file = SchemLibrary.get(name);
        if (file.isEmpty()) {
            src.sendFailure(Texts.tr("schem.unknown", name));
            return 0;
        }
        Optional<Rotation> r = rotation(rot);
        Optional<Mirror> m = mirror(mir);
        if (r.isEmpty() || m.isEmpty()) {
            src.sendFailure(Texts.tr("schem.invalid", r.isEmpty() ? rot : mir));
            return 0;
        }
        boolean enabled;
        try {
            enabled = SchemConfig.ENABLED.get();
        } catch (RuntimeException e) {
            enabled = true;
        }
        if (!enabled) {
            src.sendFailure(Texts.tr("schem.disabled"));
            return 0;
        }
        BlockPos pos = BlockPosArgument.getLoadedBlockPos(c, "pos");
        TerrainMode terrain = TerrainMode.NONE;
        if (file.get().metadata() != null && file.get().metadata().contains("SkyzerTerrain")) {
            try {
                terrain = TerrainMode.valueOf(file.get().metadata().getString("SkyzerTerrain").toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ignored) {
                terrain = TerrainMode.NONE;
            }
        }
        SchemFile f = file.get();
        long cells = (long) f.width() * f.height() * f.length();
        long start = System.nanoTime();
        PlacementTask task = SchemPlacer.place(src.getLevel(), f, pos, new PlaceSettings(r.get(), m.get(), terrain, java.util.Map.of()));
        src.sendSuccess(() -> Texts.tr("schem.start", name, pos.getX(), pos.getY(), pos.getZ()), true);
        task.onProgress(percent -> src.sendSuccess(() -> Texts.tr("schem.progress", name, percent), false));
        task.future().thenRun(() -> {
            long ms = (System.nanoTime() - start) / 1_000_000L;
            src.sendSuccess(() -> Texts.tr("schem.done", name, cells, ms), true);
        });
        return 1;
    }
}
