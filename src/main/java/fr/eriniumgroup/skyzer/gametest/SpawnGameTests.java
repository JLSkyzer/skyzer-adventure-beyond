package fr.eriniumgroup.skyzer.gametest;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.spawn.site.StructureAvoidance;
import fr.eriniumgroup.skyzer.spawn.site.WorldSamplers;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.Random;

/** Spawn : choix de l'emplacement (M12bis). */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SpawnGameTests {

    private SpawnGameTests() {}

    @GameTest(template = "empty3x3x3", batch = "spaw_echantillonnagenegenererien")
    public static void echantillonnageNeGenereRien(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        var heights = WorldSamplers.heights(level);
        var water = WorldSamplers.water(level);
        var probe = StructureAvoidance.probe(level);
        Random r = new Random(42);
        for (int i = 0; i < 200; i++) {
            int x = 20_000 + r.nextInt(100_000), z = -20_000 - r.nextInt(100_000);
            int y = heights.groundY(x, z);
            water.isWater(x, z);
            probe.hasMajorStart(x >> 4, z >> 4);
            if (level.hasChunk(x >> 4, z >> 4)) {
                h.fail("chunk chargé par l'échantillonnage en (" + x + "," + z + "), hauteur " + y);
                return;
            }
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "spaw_zonecodecallerretour")
    public static void zoneCodecAllerRetour(GameTestHelper h) {
        var z = new fr.eriniumgroup.skyzer.protection.zone.Zone("spawn", net.minecraft.world.level.Level.OVERWORLD,
                new net.minecraft.world.level.levelgen.structure.BoundingBox(-98, -64, -98, 98, 320, 98),
                java.util.EnumSet.of(fr.eriniumgroup.skyzer.protection.zone.ZoneFlag.NO_PVP, fr.eriniumgroup.skyzer.protection.zone.ZoneFlag.NO_ETAL));
        var nbt = fr.eriniumgroup.skyzer.protection.zone.Zone.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, z).result();
        var back = nbt.flatMap(t -> fr.eriniumgroup.skyzer.protection.zone.Zone.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, t).result());
        if (back.isEmpty() || !back.get().equals(z)) {
            h.fail("aller-retour du codec de zone : " + back);
            return;
        }
        h.succeed();
    }

    /** Suppose un monde neuf (supprimer run-gametest/world avant l'essai) : le site est choisi à la création, la pose faite au démarrage. */
    @GameTest(template = "empty3x3x3", batch = "spaw_etatposeapresdemarrage")
    public static void etatPoseApresDemarrage(GameTestHelper h) {
        var server = h.getLevel().getServer();
        var state = fr.eriniumgroup.skyzer.spawn.SpawnState.get(server);
        if (state.phase() != fr.eriniumgroup.skyzer.spawn.SpawnState.Phase.PLACED) {
            h.fail("phase du spawn : " + state.phase() + " (monde neuf requis)");
            return;
        }
        var rp = fr.eriniumgroup.skyzer.spawn.SpawnBootstrap.respawn(state.anchor());
        var overworld = server.overworld();
        if (!overworld.getBlockState(rp).is(net.minecraft.world.level.block.Blocks.LIGHT_WEIGHTED_PRESSURE_PLATE)) {
            h.fail("pas de plaque de pression à " + rp + " : " + overworld.getBlockState(rp));
            return;
        }
        if (!overworld.getSharedSpawnPos().equals(rp)) {
            h.fail("point de réapparition " + overworld.getSharedSpawnPos() + " au lieu de " + rp);
            return;
        }
        if (fr.eriniumgroup.skyzer.protection.zone.ZoneService.get(server).at(net.minecraft.world.level.Level.OVERWORLD, state.anchor()).isEmpty()) {
            h.fail("zone du spawn absente");
            return;
        }
        h.succeed();
    }

    // ------------------------------------------------------------------ commandes /skz spawn (tâche 14)

    private static final java.util.List<String> MESSAGES = new java.util.concurrent.CopyOnWriteArrayList<>();

    /** Exécute une commande en capturant les messages ; renvoie le code de résultat (0 si échec). */
    private static int run(net.minecraft.server.MinecraftServer server, String cmd) {
        MESSAGES.clear();
        var source = new net.minecraft.commands.CommandSourceStack(new net.minecraft.commands.CommandSource() {
            @Override public void sendSystemMessage(net.minecraft.network.chat.Component c) { MESSAGES.add(c.getString()); }
            @Override public boolean acceptsSuccess() { return true; }
            @Override public boolean acceptsFailure() { return true; }
            @Override public boolean shouldInformAdmins() { return false; }
        }, net.minecraft.world.phys.Vec3.ZERO, net.minecraft.world.phys.Vec2.ZERO, server.overworld(), 4, "test", net.minecraft.network.chat.Component.literal("test"), server, null);
        try {
            return server.getCommands().getDispatcher().execute(cmd, source);
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            MESSAGES.add(e.getMessage());
            return 0;
        }
    }

    private static fr.eriniumgroup.skyzer.spawn.SpawnState placed(GameTestHelper h) {
        var st = fr.eriniumgroup.skyzer.spawn.SpawnState.get(h.getLevel().getServer());
        if (st.phase() != fr.eriniumgroup.skyzer.spawn.SpawnState.Phase.PLACED) {
            h.fail("le spawn n'est pas posé : " + st.phase());
        }
        return st;
    }

    @GameTest(template = "empty3x3x3", batch = "spaw_info")
    public static void info(GameTestHelper h) {
        var st = placed(h);
        int r = run(h.getLevel().getServer(), "skz spawn info");
        String all = String.join(" | ", MESSAGES);
        String coords = st.anchor().getX() + ", " + st.anchor().getY() + ", " + st.anchor().getZ();
        if (r != 1 || !all.contains(coords)) {
            h.fail("info : résultat " + r + ", messages " + all + ", attendu " + coords);
            return;
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "spaw_setradius")
    public static void setradius(GameTestHelper h) {
        var server = h.getLevel().getServer();
        var st = placed(h);
        var zones = fr.eriniumgroup.skyzer.protection.zone.ZoneService.get(server);
        int avant = fr.eriniumgroup.skyzer.spawn.SpawnConfig.ZONE_MARGIN.get();
        var zoneAvant = zones.all().stream().filter(z -> z.id().equals("spawn")).findFirst().orElse(null);
        if (zoneAvant == null) {
            h.fail("zone spawn absente");
            return;
        }
        int largeurAvant = zoneAvant.box().getXSpan();
        try {
            int r = run(server, "skz spawn setradius " + (avant + 8));
            var zoneApres = zones.all().stream().filter(z -> z.id().equals("spawn")).findFirst().orElseThrow();
            if (r != 1 || zoneApres.box().getXSpan() != largeurAvant + 16 || zoneApres.box().minX() != zoneAvant.box().minX() - 8) {
                h.fail("setradius : résultat " + r + ", largeur " + largeurAvant + " -> " + zoneApres.box().getXSpan());
                return;
            }
            if (run(server, "skz spawn setradius 300") != 0) {
                h.fail("setradius 300 devrait être refusé (0..256)");
                return;
            }
        } finally {
            run(server, "skz spawn setradius " + avant);
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "spaw_regeneratedemandeconfirmation")
    public static void regenerateDemandeConfirmation(GameTestHelper h) {
        var server = h.getLevel().getServer();
        var st = placed(h);
        long placeAvant = st.placedAt();
        if (run(server, "skz spawn regenerate") != 1 || MESSAGES.isEmpty()) {
            h.fail("regenerate sans code devrait demander confirmation");
            return;
        }
        String msg = String.join(" ", MESSAGES);
        var m = java.util.regex.Pattern.compile("confirm ([0-9]{4})").matcher(msg);
        if (!m.find()) {
            h.fail("code à 4 chiffres absent du message : " + msg);
            return;
        }
        String bon = m.group(1), mauvais = bon.equals("0000") ? "0001" : "0000";
        if (run(server, "skz spawn regenerate confirm " + mauvais) != 0) {
            h.fail("un mauvais code a été accepté");
            return;
        }
        if (st.placedAt() != placeAvant) {
            h.fail("l'état a changé sans confirmation valable");
            return;
        }
        h.succeed();
    }

    // ------------------------------------------------------------------ remplacement des repères (tâche 15)

    private static void poserAvecRepere(GameTestHelper h, String bloc) throws java.io.IOException {
        try (var in = SpawnGameTests.class.getResourceAsStream("/assets/skyzer_beyond/schem/test/mini_v2.schem")) {
            var f = fr.eriniumgroup.skyzer.schem.SchemReader.read(in);
            net.minecraft.core.BlockPos ancre = h.absolutePos(new net.minecraft.core.BlockPos(1, 0, 1));
            var repere = new fr.eriniumgroup.skyzer.spawn.markers.Reperes.Repere(bloc, net.minecraft.core.BlockPos.ZERO, "test");
            var t = fr.eriniumgroup.skyzer.schem.SchemPlacer.place(h.getLevel(), f, ancre, new fr.eriniumgroup.skyzer.schem.PlaceSettings(
                    net.minecraft.world.level.block.Rotation.NONE, net.minecraft.world.level.block.Mirror.NONE, fr.eriniumgroup.skyzer.schem.TerrainMode.NONE,
                    fr.eriniumgroup.skyzer.spawn.markers.SpawnMarkers.build(ancre, java.util.List.of(repere))));
            t.runToCompletion();
        }
    }

    @GameTest(template = "empty3x3x3", batch = "spaw_reperesremplaces")
    public static void reperesRemplaces(GameTestHelper h) throws java.io.IOException {
        poserAvecRepere(h, "skyzer_beyond:borne");
        var centre = h.getBlockState(new net.minecraft.core.BlockPos(1, 0, 1));
        if (!centre.is(fr.eriniumgroup.skyzer.economy.EconomyContent.BORNE.get())) {
            h.fail("le repère borne n'a pas remplacé la lodestone : " + centre);
            return;
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "spaw_repereinexistantconserveleblocdufichier")
    public static void repereInexistantConserveLeBlocDuFichier(GameTestHelper h) throws java.io.IOException {
        poserAvecRepere(h, "skyzer_beyond:repere_inexistant_test");
        if (!h.getBlockState(new net.minecraft.core.BlockPos(1, 0, 1)).is(net.minecraft.world.level.block.Blocks.LODESTONE)) {
            h.fail("la lodestone devait rester");
            return;
        }
        if (!fr.eriniumgroup.skyzer.schem.MissingBlocks.shared().seen().contains("skyzer_beyond:repere_inexistant_test")) {
            h.fail("le bloc absent n'a pas été signalé");
            return;
        }
        h.succeed();
    }
}
