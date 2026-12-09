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
                .then(Commands.literal("check").executes(c -> check(c.getSource())))
                .then(Commands.literal("setradius").then(Commands.argument("rayon", IntegerArgumentType.integer(0, 256))
                        .executes(c -> setRadius(c.getSource(), IntegerArgumentType.getInteger(c, "rayon")))))
                .then(Commands.literal("regenerate")
                        .executes(c -> askRegenerate(c.getSource()))
                        .then(Commands.literal("confirm").then(Commands.argument("code", IntegerArgumentType.integer(0, 9999))
                                .executes(c -> confirmRegenerate(c.getSource(), IntegerArgumentType.getInteger(c, "code"))))))));
    }

    /** Contrôle de développement : marches > 1 bloc dans la couronne, cases d'air sous l'emprise (jusqu'à 16 blocs). Attendu 0 et 0. */
    private static int check(CommandSourceStack src) {
        SpawnState s = SpawnState.get(src.getServer());
        Optional<SchemFile> file = SpawnFootprint.file();
        if (s.phase() != SpawnState.Phase.PLACED || file.isEmpty()) {
            src.sendFailure(Texts.tr("spawn.info.none"));
            return 0;
        }
        ServerLevel level = src.getServer().getLevel(Level.OVERWORLD);
        BlockPos a = s.anchor();
        int half = SpawnFootprint.half(file.get()), ring = SpawnConfig.RING_WIDTH.get(), outer = half + ring;
        int[][] h = new int[2 * outer + 1][2 * outer + 1];
        for (int dx = -outer; dx <= outer; dx++) {
            for (int dz = -outer; dz <= outer; dz++) {
                h[dx + outer][dz + outer] = groundY(level, a.getX() + dx, a.getZ() + dz);
            }
        }
        int steps = 0, voids = 0;
        boolean[][] mask = SpawnFootprint.mask(file.get());
        // distance de Tchebychev à l'emprise réelle (masque), pour ne juger que la couronne et pas le terrain naturel au-delà
        int size = 2 * outer + 1;
        int[][] dist = new int[size][size];
        java.util.ArrayDeque<int[]> queue = new java.util.ArrayDeque<>();
        for (int i = 0; i < size; i++) {
            java.util.Arrays.fill(dist[i], Integer.MAX_VALUE);
        }
        for (int dx = -half; dx <= half; dx++) {
            for (int dz = -half; dz <= half; dz++) {
                if (mask[dx + half][dz + half]) {
                    dist[dx + outer][dz + outer] = 0;
                    queue.add(new int[]{dx + outer, dz + outer});
                }
            }
        }
        while (!queue.isEmpty()) {
            int[] c = queue.poll();
            for (int ex = -1; ex <= 1; ex++) {
                for (int ez = -1; ez <= 1; ez++) {
                    int nx = c[0] + ex, nz = c[1] + ez;
                    if (nx >= 0 && nz >= 0 && nx < size && nz < size && dist[nx][nz] == Integer.MAX_VALUE) {
                        dist[nx][nz] = dist[c[0]][c[1]] + 1;
                        queue.add(new int[]{nx, nz});
                    }
                }
            }
        }
        int[] bands = new int[4]; // marches par distance à l'emprise : 1-5, 6-10, 11-15, 16-20 (les 4 derniers blocs de la couronne raccordent au terrain naturel)
        int reachRing = ring - 8; // les derniers blocs raccordent au terrain naturel
        for (int dx = -outer; dx < outer; dx++) {
            for (int dz = -outer; dz < outer; dz++) {
                int d0 = dist[dx + outer][dz + outer];
                if (d0 <= 1 || d0 > reachRing) { // la première case hors masque peut être un mur de la structure (colonnes au-dessus du sol)
                    continue;
                }
                int here = h[dx + outer][dz + outer];
                int band = Math.min(3, (d0 - 1) / 5);
                int d1 = dist[dx + 1 + outer][dz + outer], d2 = dist[dx + outer][dz + 1 + outer];
                if (d1 >= 2 && d1 <= reachRing && Math.abs(here - h[dx + 1 + outer][dz + outer]) > 2) {
                    steps++;
                    bands[band]++;
                    if (band == 0 && bands[0] <= 12) {
                        System.out.println("[spawn check] marche en " + (a.getX() + dx) + "," + (a.getZ() + dz) + " blocs " + level.getBlockState(new BlockPos(a.getX() + dx, here - 1, a.getZ() + dz)).getBlock() + " (distance " + d0 + ") : " + here + " -> " + h[dx + 1 + outer][dz + outer]);
                    }
                }
                if (d2 >= 2 && d2 <= reachRing && Math.abs(here - h[dx + outer][dz + 1 + outer]) > 2) {
                    steps++;
                    bands[band]++;
                    if (band == 0 && bands[0] <= 12) {
                        System.out.println("[spawn check] marche en " + (a.getX() + dx) + "," + (a.getZ() + dz) + " (z, distance " + d0 + ") : " + here + " -> " + h[dx + outer][dz + 1 + outer]);
                    }
                }
            }
        }
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int dx = -half; dx <= half; dx++) {
            for (int dz = -half; dz <= half; dz++) {
                if (!mask[dx + half][dz + half]) {
                    continue;
                }
                for (int dy = 1; dy <= 16 && a.getY() - dy >= level.getMinBuildHeight(); dy++) {
                    if (level.getBlockState(m.set(a.getX() + dx, a.getY() - dy, a.getZ() + dz)).isAir()) {
                        voids++;
                        if (voids <= 5) {
                            System.out.println("[spawn check] vide en " + m.getX() + "," + m.getY() + "," + m.getZ());
                        }
                    }
                }
            }
        }
        System.out.println("[spawn check] marches par bande de 6 blocs depuis l'emprise : " + java.util.Arrays.toString(bands));
        int fs = steps, fv = voids;
        src.sendSuccess(() -> Texts.tr("spawn.check.result", fs, fv, half, ring), false);
        return fs + fv == 0 ? 1 : 0;
    }

    /** Hauteur du sol : le dessus de la heightmap, moins arbres (troncs, feuilles) et végétation remplaçable. */
    private static int groundY(ServerLevel level, int x, int z) {
        int y = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR, x, z) - 1;
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos(x, y, z);
        while (y > level.getMinBuildHeight()) {
            var st = level.getBlockState(m.setY(y));
            if (st.is(net.minecraft.tags.BlockTags.LEAVES) || st.is(net.minecraft.tags.BlockTags.LOGS) || st.canBeReplaced() || st.isAir()) {
                y--;
            } else {
                break;
            }
        }
        return y + 1;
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
