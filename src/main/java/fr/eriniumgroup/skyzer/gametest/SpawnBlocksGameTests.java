package fr.eriniumgroup.skyzer.gametest;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.protection.zone.Zone;
import fr.eriniumgroup.skyzer.protection.zone.ZoneFlag;
import fr.eriniumgroup.skyzer.protection.zone.ZoneService;
import fr.eriniumgroup.skyzer.spawn.entity.SpawnEntities;
import fr.eriniumgroup.skyzer.spawn.entity.SpawnSentinel;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.EnumSet;

/** Entités et blocs du spawn (M12bis, tâches 16 et suivantes). Plateforme à y = 150. */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SpawnBlocksGameTests {

    private static final int Y0 = 150;

    private SpawnBlocksGameTests() {}

    private static BlockPos centre(GameTestHelper h) {
        BlockPos a = h.absolutePos(new BlockPos(1, 0, 1));
        return new BlockPos(a.getX(), Y0, a.getZ());
    }

    private static void plateforme(GameTestHelper h) {
        BlockPos c = centre(h);
        for (int dx = -14; dx <= 14; dx++) {
            for (int dz = -14; dz <= 14; dz++) {
                h.getLevel().setBlock(c.offset(dx, -1, dz), Blocks.STONE.defaultBlockState(), 2);
            }
        }
    }

    private static SpawnSentinel sentinelle(GameTestHelper h, BlockPos at) {
        SpawnSentinel s = SpawnEntities.SENTINELLE.get().create(h.getLevel());
        s.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
        h.getLevel().addFreshEntity(s);
        return s;
    }

    @GameTest(template = "empty3x3x3", batch = "spaw_sentinelleinvulnerable")
    public static void sentinelleInvulnerable(GameTestHelper h) {
        plateforme(h);
        SpawnSentinel s = sentinelle(h, centre(h));
        ServerPlayer p = TestPlayers.join(h, "Sv" + Integer.toString(new java.util.Random().nextInt(100000), 36));
        float avant = s.getHealth();
        s.hurt(h.getLevel().damageSources().playerAttack(p), 1000);
        boolean intacte = s.getHealth() == avant && s.isAlive();
        s.hurt(h.getLevel().damageSources().genericKill(), 1000);
        boolean tuable = !s.isAlive();
        TestPlayers.leave(p);
        s.discard();
        if (!intacte || !tuable) {
            h.fail("sentinelle : intacte après coup " + intacte + ", tuée par /kill " + tuable);
            return;
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", timeoutTicks = 100, batch = "spaw_sentinelleimmobile")
    public static void sentinelleImmobile(GameTestHelper h) {
        plateforme(h);
        BlockPos c = centre(h);
        SpawnSentinel s = sentinelle(h, c);
        Mob pousseur = (Mob) EntityType.PIG.create(h.getLevel());
        pousseur.moveTo(c.getX() + 1.6, c.getY(), c.getZ() + 0.5, 0, 0);
        h.getLevel().addFreshEntity(pousseur);
        Vec3 depart = s.position();
        h.runAfterDelay(40, () -> {
            double d = s.position().distanceTo(depart);
            s.discard();
            pousseur.discard();
            if (d > 0.01) {
                h.fail("la sentinelle a bougé de " + d);
            } else {
                h.succeed();
            }
        });
    }

    @GameTest(template = "empty3x3x3", timeoutTicks = 140, batch = "spaw_ondederepulsion")
    public static void ondeDeRepulsion(GameTestHelper h) {
        plateforme(h);
        BlockPos c = centre(h);
        SpawnSentinel s = sentinelle(h, c.offset(10, 0, 0));
        Zone z = new Zone("test_onde_" + System.nanoTime(), Level.OVERWORLD,
                new BoundingBox(c.getX() - 3, c.getY() - 5, c.getZ() - 3, c.getX() + 3, c.getY() + 10, c.getZ() + 3), EnumSet.of(ZoneFlag.REPEL_HOSTILES));
        ZoneService.get(h.getLevel().getServer()).put(z);
        ServerPlayer p = TestPlayers.join(h, "So" + Integer.toString(new java.util.Random().nextInt(100000), 36));
        p.teleportTo(c.getX() + 0.5, c.getY(), c.getZ() + 8.5);
        Mob zombie = (Mob) EntityType.ZOMBIE.create(h.getLevel());
        zombie.moveTo(c.getX() + 0.5, c.getY(), c.getZ() + 0.5, 0, 0);
        zombie.setNoAi(true);
        zombie.setPersistenceRequired();
        h.getLevel().addFreshEntity(zombie);
        h.runAfterDelay(60, () -> {
            int n = s.repelCount();
            ZoneService.get(h.getLevel().getServer()).remove(z.id());
            TestPlayers.leave(p);
            s.discard();
            zombie.discard();
            if (n != 1) {
                h.fail("animation repel déclenchée " + n + " fois (attendu 1)");
            } else {
                h.succeed();
            }
        });
    }

    // ------------------------------------------------------------------ Arche de voyage (tâche 18)

    private static fr.eriniumgroup.skyzer.essentials.warp.Warp warpPublic(ServerPlayer p, String nom) {
        return new fr.eriniumgroup.skyzer.essentials.warp.Warp(nom,
                new fr.eriniumgroup.skyzer.essentials.teleport.TeleportTarget(p.level().dimension(), p.position().add(30, 0, 0), 0, 0),
                new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.COMPASS), java.util.Optional.empty(),
                java.util.Map.of("fr_fr", "Essai", "en_us", "Test"), 0, true);
    }

    private static void poserArche(GameTestHelper h, BlockPos c) {
        var arche = fr.eriniumgroup.skyzer.spawn.SpawnBlocks.ARCHE.get();
        h.getLevel().setBlock(c, arche.defaultBlockState(), 2);
        h.getLevel().setBlock(c.above(), arche.defaultBlockState().setValue(fr.eriniumgroup.skyzer.spawn.block.ArcheVoyageBlock.CORE, false), 2);
    }

    @GameTest(template = "empty3x3x3", timeoutTicks = 120, batch = "spaw_archeouvreleswarps")
    public static void archeOuvreLesWarps(GameTestHelper h) {
        plateforme(h);
        BlockPos c = centre(h);
        poserArche(h, c);
        ServerPlayer p = TestPlayers.join(h, "Sa" + Integer.toString(new java.util.Random().nextInt(100000), 36));
        var ws = fr.eriniumgroup.skyzer.essentials.warp.WarpService.get();
        String nom = "arche_" + Integer.toString(new java.util.Random().nextInt(100000), 36);
        ws.put(warpPublic(p, nom));
        p.teleportTo(h.getLevel(), c.getX() + 0.5, c.getY(), c.getZ() + 0.5, 0, 0);
        p.move(net.minecraft.world.entity.MoverType.SELF, net.minecraft.world.phys.Vec3.ZERO); // déclenche entityInside comme un pas du joueur
        h.runAfterDelay(20, () -> {
            var pos = fr.eriniumgroup.skyzer.web.WebSessions.pos(p);
            var ecran = fr.eriniumgroup.skyzer.web.WebSessions.current(p);
            ws.remove(nom);
            TestPlayers.leave(p);
            h.getLevel().setBlock(c, Blocks.AIR.defaultBlockState(), 2);
            h.getLevel().setBlock(c.above(), Blocks.AIR.defaultBlockState(), 2);
            if (pos.isEmpty() || !pos.get().equals(c) || ecran.isEmpty() || !ecran.get().equals("warps")) {
                h.fail("écran " + ecran + " position " + pos + " (cœur attendu " + c + ")");
            } else {
                h.succeed();
            }
        });
    }

    @GameTest(template = "empty3x3x3", timeoutTicks = 120, batch = "spaw_voyagerefuseloin")
    public static void voyageRefuseLoin(GameTestHelper h) {
        plateforme(h);
        BlockPos c = centre(h);
        poserArche(h, c);
        ServerPlayer p = TestPlayers.join(h, "Sl" + Integer.toString(new java.util.Random().nextInt(100000), 36));
        var ws = fr.eriniumgroup.skyzer.essentials.warp.WarpService.get();
        String nom = "loin_" + Integer.toString(new java.util.Random().nextInt(100000), 36);
        ws.put(warpPublic(p, nom));
        fr.eriniumgroup.skyzer.essentials.teleport.TeleportService.resetForTests();
        fr.eriniumgroup.skyzer.web.WebSessions.open(p, "warps", c);
        p.teleportTo(h.getLevel(), c.getX() + 20.5, c.getY(), c.getZ() + 0.5, 0, 0);
        fr.eriniumgroup.skyzer.web.WebActionRouter.dispatch(p, new fr.eriniumgroup.skyzer.web.packet.C2SWebAction("warps", "travel", "{\"name\":\"" + nom + "\"}"));
        h.runAfterDelay(5, () -> {
            boolean attente = fr.eriniumgroup.skyzer.essentials.teleport.TeleportService.isPending(p.getUUID());
            ws.remove(nom);
            TestPlayers.leave(p);
            h.getLevel().setBlock(c, Blocks.AIR.defaultBlockState(), 2);
            h.getLevel().setBlock(c.above(), Blocks.AIR.defaultBlockState(), 2);
            if (attente) {
                h.fail("un départ a été lancé depuis 20 blocs de l'arche");
            } else {
                h.succeed();
            }
        });
    }

    @GameTest(template = "empty3x3x3", batch = "spaw_fortuneenregistre")
    public static void fortuneEnregistre(GameTestHelper h) {
        var ids = fr.eriniumgroup.skyzer.spawn.board.Leaderboards.ids();
        var format = fr.eriniumgroup.skyzer.spawn.board.Leaderboards.format("fortune");
        if (!ids.contains("fortune") || format != fr.eriniumgroup.skyzer.spawn.board.Leaderboards.ValueFormat.MONEY) {
            h.fail("classement fortune : ids " + ids + ", format " + format);
            return;
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "spaw_pantheoncadre")
    public static void pantheonPorteLeCadre(GameTestHelper h) {
        var server = h.getLevel().getServer();
        var a = java.util.UUID.randomUUID();
        var b = java.util.UUID.randomUUID();
        var cosmetics = fr.eriniumgroup.skyzer.contracts.profile.CosmeticService.get(server);
        cosmetics.unlock(a, "frame_seve");
        boolean actif = cosmetics.setActiveFrame(a, "frame_seve");
        String id = "test_cadre_" + Integer.toString(new java.util.Random().nextInt(100000), 36);
        fr.eriniumgroup.skyzer.spawn.board.Leaderboards.register(id, (s, n) -> java.util.List.of(
                new fr.eriniumgroup.skyzer.spawn.board.LeaderboardEntry(a, "CadreA", 2),
                new fr.eriniumgroup.skyzer.spawn.board.LeaderboardEntry(b, "CadreB", 1)));
        var etat = fr.eriniumgroup.skyzer.spawn.board.PantheonScreen.state(server);
        fr.eriniumgroup.skyzer.spawn.board.Leaderboards.unregister(id);
        cosmetics.setActiveFrame(a, null);
        java.util.List<String> cadres = new java.util.ArrayList<>();
        for (var board : etat.getAsJsonArray("boards")) {
            if (id.equals(board.getAsJsonObject().get("id").getAsString())) {
                board.getAsJsonObject().getAsJsonArray("entries").forEach(e -> cadres.add(
                        e.getAsJsonObject().getAsJsonObject("avatar").get("frame").getAsString()));
            }
        }
        if (!actif || !cadres.equals(java.util.List.of("seve", "none"))) {
            h.fail("cadres du Panthéon : " + cadres + ", activation " + actif);
            return;
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "spaw_pantheonrafraichit")
    public static void pantheonRafraichit(GameTestHelper h) {
        var server = h.getLevel().getServer();
        int[] appels = {0};
        String id = "test_panth_" + Integer.toString(new java.util.Random().nextInt(100000), 36);
        fr.eriniumgroup.skyzer.spawn.board.Leaderboards.register(id, (s, n) -> {
            appels[0]++;
            return java.util.List.of();
        });
        var be = new fr.eriniumgroup.skyzer.spawn.board.PantheonBlockEntity(BlockPos.ZERO,
                fr.eriniumgroup.skyzer.spawn.SpawnBlocks.PANTHEON.get().defaultBlockState());
        be.refreshIfDue(server, 1_000_000L);
        be.refreshIfDue(server, 1_030_000L);
        int apres30s = appels[0];
        be.refreshIfDue(server, 1_061_000L);
        int apres61s = appels[0];
        fr.eriniumgroup.skyzer.spawn.board.Leaderboards.unregister(id);
        if (apres30s != 1 || apres61s != 2) {
            h.fail("calculs après 30 s : " + apres30s + " (attendu 1), après 61 s : " + apres61s + " (attendu 2)");
            return;
        }
        h.succeed();
    }
}
