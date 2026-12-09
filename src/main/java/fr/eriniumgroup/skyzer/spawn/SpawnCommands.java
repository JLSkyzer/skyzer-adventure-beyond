package fr.eriniumgroup.skyzer.spawn;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import fr.eriniumgroup.skyzer.core.command.SkzRoot;
import fr.eriniumgroup.skyzer.core.permission.Perms;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.protection.zone.Zone;
import fr.eriniumgroup.skyzer.protection.zone.ZoneService;
import fr.eriniumgroup.skyzer.schem.PlaceSettings;
import fr.eriniumgroup.skyzer.schem.SchemFile;
import fr.eriniumgroup.skyzer.schem.SchemPlacer;
import fr.eriniumgroup.skyzer.schem.TerrainMode;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;

/** {@code /skz spawn info|setradius <r>|regenerate [confirm <code>]}. */
public final class SpawnCommands {

    private static final long CODE_TTL_TICKS = 60 * 20L;
    private static String code;
    private static long codeExpires;

    private SpawnCommands() {}

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(SkzRoot.literal().then(Commands.literal("spawn").requires(Perms.command("skz.spawn", false))
                .then(Commands.literal("info").executes(c -> info(c.getSource())))
                .then(Commands.literal("setradius").then(Commands.argument("rayon", IntegerArgumentType.integer(0, 256))
                        .executes(c -> setRadius(c.getSource(), IntegerArgumentType.getInteger(c, "rayon")))))
                .then(Commands.literal("regenerate")
                        .executes(c -> askRegenerate(c.getSource()))
                        .then(Commands.literal("confirm").then(Commands.argument("code", IntegerArgumentType.integer(0, 9999))
                                .executes(c -> confirmRegenerate(c.getSource(), IntegerArgumentType.getInteger(c, "code"))))))));
    }

    private static int info(CommandSourceStack src) {
        SpawnState s = SpawnState.get(src.getServer());
        if (s.phase() == SpawnState.Phase.NONE) {
            src.sendFailure(Texts.tr("spawn.info.none"));
            return 0;
        }
        BlockPos a = s.anchor();
        var site = s.site();
        src.sendSuccess(() -> Texts.tr("spawn.info.position", a.getX(), a.getY(), a.getZ()), false);
        src.sendSuccess(() -> Texts.tr("spawn.info.site", site.valid() ? Texts.tr("spawn.info.valid") : Texts.tr("spawn.info.invalid", site.reason()),
                site.relief()), false);
        src.sendSuccess(() -> Texts.tr("spawn.info.state", s.phase().name(), s.placedAt()), false);
        src.sendSuccess(() -> Texts.tr("spawn.info.margin", SpawnConfig.ZONE_MARGIN.get()), false);
        return 1;
    }

    private static int setRadius(CommandSourceStack src, int margin) {
        SpawnConfig.ZONE_MARGIN.set(margin);
        SpawnState s = SpawnState.get(src.getServer());
        ServerLevel level = src.getServer().overworld();
        Optional<SchemFile> f = SpawnFootprint.file();
        if (s.phase() == SpawnState.Phase.PLACED && f.isPresent()) {
            ZoneService zones = ZoneService.get(src.getServer());
            Zone old = zones.all().stream().filter(z -> z.id().equals("spawn")).findFirst().orElse(null);
            BlockPos a = s.anchor();
            int reach = SpawnFootprint.half(f.get()) + margin;
            zones.put(new Zone("spawn", Level.OVERWORLD, new BoundingBox(a.getX() - reach, level.getMinBuildHeight(), a.getZ() - reach,
                    a.getX() + reach, level.getMaxBuildHeight(), a.getZ() + reach),
                    old != null ? old.flags() : java.util.EnumSet.allOf(fr.eriniumgroup.skyzer.protection.zone.ZoneFlag.class)));
        }
        src.sendSuccess(() -> Texts.tr("spawn.setradius.done", margin), true);
        return 1;
    }

    private static int askRegenerate(CommandSourceStack src) {
        SpawnState s = SpawnState.get(src.getServer());
        if (s.phase() != SpawnState.Phase.PLACED) {
            src.sendFailure(Texts.tr("spawn.info.none"));
            return 0;
        }
        code = String.format("%04d", ThreadLocalRandom.current().nextInt(10_000));
        codeExpires = src.getServer().overworld().getGameTime() + CODE_TTL_TICKS;
        String shown = code;
        src.sendSuccess(() -> Texts.tr("spawn.regenerate.confirm", shown), false);
        return 1;
    }

    private static int confirmRegenerate(CommandSourceStack src, int given) {
        ServerLevel level = src.getServer().overworld();
        if (code == null || level.getGameTime() > codeExpires) {
            code = null;
            src.sendFailure(Texts.tr("spawn.regenerate.expired"));
            return 0;
        }
        if (!code.equals(String.format("%04d", given))) {
            src.sendFailure(Texts.tr("spawn.regenerate.badcode"));
            return 0;
        }
        code = null;
        Optional<SchemFile> f = SpawnFootprint.file();
        SpawnState s = SpawnState.get(src.getServer());
        if (f.isEmpty() || s.phase() != SpawnState.Phase.PLACED) {
            src.sendFailure(Texts.tr("spawn.info.none"));
            return 0;
        }
        var task = SchemPlacer.place(level, f.get(), s.anchor(), new PlaceSettings(Rotation.NONE, Mirror.NONE, TerrainMode.BEARD,
                fr.eriniumgroup.skyzer.spawn.markers.SpawnMarkers.build(s.anchor(), fr.eriniumgroup.skyzer.spawn.markers.Reperes.bundled())));
        task.future().thenRun(() -> src.getServer().execute(() -> src.sendSuccess(() -> Texts.tr("spawn.regenerate.done"), true)));
        src.sendSuccess(() -> Texts.tr("spawn.regenerate.started"), true);
        return 1;
    }
}
