package fr.eriniumgroup.skyzer.gametest;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.essentials.home.Home;
import fr.eriniumgroup.skyzer.essentials.home.HomeData;
import fr.eriniumgroup.skyzer.essentials.player.PlayerLookup;
import fr.eriniumgroup.skyzer.essentials.player.PlayerRecords;
import fr.eriniumgroup.skyzer.essentials.teleport.TeleportService;
import fr.eriniumgroup.skyzer.essentials.teleport.TeleportTarget;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

/** Essentials (M3, tâches 1 à 5). Noms uniques : les fiches survivent d'un test à l'autre. */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class EssentialsGameTests {

    private EssentialsGameTests() {}

    private static String name(String p) {
        return p + Integer.toString(new java.util.Random().nextInt(1_000_000), 36);
    }

    private static TeleportTarget away(ServerPlayer p, double dx) {
        return new TeleportTarget(p.level().dimension(), p.position().add(dx, 0, 0), 0, 0);
    }

    @GameTest(template = "empty3x3x3")
    public static void unJoueurEntreEtSort(GameTestHelper h) {
        ServerPlayer p = TestPlayers.join(h, name("Lv"));
        TestPlayers.leave(p);
        h.assertTrue(h.getLevel().getServer().getPlayerList().getPlayer(p.getUUID()) == null, "joueur resté");
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void connexionEnregistree(GameTestHelper h) {
        String n = name("Sn");
        ServerPlayer p = TestPlayers.join(h, n);
        PlayerRecords r = PlayerRecords.get(h.getLevel().getServer());
        h.assertTrue(r.byName(n.toLowerCase()).map(x -> x.id().equals(p.getUUID())).orElse(false), "recherche insensible à la casse");
        TestPlayers.leave(p);
        h.assertTrue(r.byId(p.getUUID()).orElseThrow().lastSeen() > 0, "lastSeen");
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void nomInconnuNestPasInvente(GameTestHelper h) {
        h.assertTrue(PlayerLookup.resolve(h.getLevel().getServer(), "JamaisVu42").isEmpty(), "profil inventé");
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", timeoutTicks = 260)
    public static void immobileTeleporteApres60Ticks(GameTestHelper h) {
        ServerPlayer p = TestPlayers.join(h, name("Tp"));
        TeleportService.resetForTests();
        h.runAfterDelay(15, () -> {
        Vec3 start = p.position();
        TeleportService.start(p, away(p, 20), "x", true);
        h.runAfterDelay(50, () -> h.assertTrue(p.position().distanceTo(start) < 0.1, "parti trop tôt"));
        h.runAfterDelay(75, () -> {
            h.assertTrue(Math.abs(p.getX() - (start.x + 20)) < 1, "pas arrivé : " + p.position());
            h.assertTrue(PlayerRecords.get(p.server).byId(p.getUUID()).orElseThrow().backPos() != null, "back non mémorisé");
            h.succeed();
        });
        });
    }

    @GameTest(template = "empty3x3x3", timeoutTicks = 260)
    public static void mouvementAnnule(GameTestHelper h) {
        ServerPlayer p = TestPlayers.join(h, name("Mv"));
        TeleportService.resetForTests();
        h.runAfterDelay(15, () -> {
        Vec3 start = p.position();
        TeleportService.start(p, away(p, 20), "mv", true);
        h.runAfterDelay(20, () -> p.teleportTo(h.getLevel(), start.x + 1, start.y, start.z, 0, 0));
        h.runAfterDelay(80, () -> {
            h.assertTrue(Math.abs(p.getX() - (start.x + 1)) < 0.5, "téléporté malgré le pas : " + p.position());
            h.assertTrue(!TeleportService.isPending(p.getUUID()), "attente restée");
            h.succeed();
        });
        });
    }

    @GameTest(template = "empty3x3x3", timeoutTicks = 260)
    public static void degatAnnule(GameTestHelper h) {
        ServerPlayer p = TestPlayers.join(h, name("Dg"));
        TeleportService.resetForTests();
        h.runAfterDelay(15, () -> {
        Vec3 start = p.position();
        TeleportService.start(p, away(p, 20), "dg", true);
        h.runAfterDelay(20, () -> {
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(new net.minecraftforge.event.entity.living.LivingHurtEvent(p, h.getLevel().damageSources().generic(), 1f));
            h.assertTrue(!TeleportService.isPending(p.getUUID()), "attente non annulée par le coup");
        });
        h.runAfterDelay(80, () -> {
            h.assertTrue(p.position().distanceTo(start) < 1.5, "téléporté malgré le coup : " + p.position());
            h.succeed();
        });
        });
    }

    @GameTest(template = "empty3x3x3", timeoutTicks = 260)
    public static void deconnexionPendantLeDelaiAnnule(GameTestHelper h) {
        ServerPlayer p = TestPlayers.join(h, name("Dc"));
        TeleportService.resetForTests();
        h.runAfterDelay(15, () -> {
        UUID id = p.getUUID();
        TeleportService.start(p, away(p, 20), "dc", true);
        h.runAfterDelay(20, () -> TestPlayers.leave(p));
        h.runAfterDelay(90, () -> {
            h.assertTrue(!TeleportService.isPending(id), "attente restée");
            h.succeed();
        });
        });
    }

    @GameTest(template = "empty3x3x3")
    public static void limiteRespectee(GameTestHelper h) {
        HomeData d = HomeData.get(h.getLevel().getServer());
        UUID id = UUID.randomUUID();
        TeleportTarget t = new TeleportTarget(h.getLevel().dimension(), Vec3.ZERO, 0, 0);
        h.assertTrue(d.set(id, new Home("a", t), 2) == HomeData.SetResult.CREATED, "a");
        h.assertTrue(d.set(id, new Home("b", t), 2) == HomeData.SetResult.CREATED, "b");
        h.assertTrue(d.set(id, new Home("c", t), 2) == HomeData.SetResult.LIMIT, "c");
        h.assertTrue(d.set(id, new Home("a", t), 2) == HomeData.SetResult.REPLACED, "a remplacé");
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void dimensionAbsenteRefusee(GameTestHelper h) {
        ServerPlayer p = TestPlayers.join(h, name("Dm"));
        HomeData d = HomeData.get(p.server);
        ResourceKey<net.minecraft.world.level.Level> absent = ResourceKey.create(Registries.DIMENSION, new ResourceLocation("absent:monde"));
        d.set(p.getUUID(), new Home("home", new TeleportTarget(absent, Vec3.ZERO, 0, 0)), 3);
        p.server.getCommands().performPrefixedCommand(p.createCommandSourceStack(), "home");
        h.assertTrue(!TeleportService.isPending(p.getUUID()), "téléportation lancée");
        h.assertTrue(d.get(p.getUUID(), "home").isPresent(), "home perdu");
        h.succeed();
    }

    // ---- Warps (tâche 6) ----

    private static fr.eriniumgroup.skyzer.essentials.warp.Warp warp(ServerPlayer p, String n, long cost, boolean pub, double dx) {
        return new fr.eriniumgroup.skyzer.essentials.warp.Warp(n, away(p, dx), new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.COMPASS),
                java.util.Optional.empty(), java.util.Map.of("fr_fr", "Essai", "en_us", "Test"), cost, pub);
    }

    @GameTest(template = "empty3x3x3")
    public static void warpCodecAllerRetour(GameTestHelper h) {
        ServerPlayer p = TestPlayers.join(h, name("Wc"));
        var w = warp(p, "essai_codec", 15_000, false, 5);
        var j = fr.eriniumgroup.skyzer.essentials.warp.Warp.CODEC.encodeStart(com.mojang.serialization.JsonOps.INSTANCE, w).result().orElseThrow();
        var back = fr.eriniumgroup.skyzer.essentials.warp.Warp.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE, j).result().orElseThrow();
        h.assertTrue(back.name().equals(w.name()) && back.target().equals(w.target()) && back.costCents() == 15_000 && !back.isPublic()
                && back.description().equals(w.description()) && back.icon().getItem() == w.icon().getItem(), "aller-retour : " + back);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", timeoutTicks = 260)
    public static void warpPayantDebiteALArrivee(GameTestHelper h) {
        ServerPlayer p = TestPlayers.join(h, name("Wp"));
        TeleportService.resetForTests();
        var ws = fr.eriniumgroup.skyzer.essentials.warp.WarpService.get();
        String n = "pay_" + Integer.toString(new java.util.Random().nextInt(100000), 36);
        ws.put(warp(p, n, 15_000, true, 20));
        var eco = fr.eriniumgroup.skyzer.economy.EconomyService.get(p.server);
        eco.credit(p.getUUID(), 20_000, fr.eriniumgroup.skyzer.economy.TxType.ADMIN, "t");
        long before = eco.balance(p.getUUID());
        h.runAfterDelay(15, () -> {
            h.assertTrue(ws.travel(p, n, true) == fr.eriniumgroup.skyzer.essentials.warp.WarpService.TravelResult.STARTED, "départ refusé");
            h.runAfterDelay(30, () -> h.assertTrue(eco.balance(p.getUUID()) == before, "débité avant l'arrivée"));
            h.runAfterDelay(75, () -> {
                h.assertTrue(eco.balance(p.getUUID()) == before - 15_000, "solde : " + eco.balance(p.getUUID()));
                ws.remove(n);
                h.succeed();
            });
        });
    }

    @GameTest(template = "empty3x3x3")
    public static void warpSansPermissionInvisible(GameTestHelper h) {
        ServerPlayer p = TestPlayers.join(h, name("Wn"));
        var ws = fr.eriniumgroup.skyzer.essentials.warp.WarpService.get();
        String n = "prive_" + Integer.toString(new java.util.Random().nextInt(100000), 36);
        ws.put(warp(p, n, 0, false, 5));
        h.assertTrue(ws.visibleTo(p).stream().noneMatch(w -> w.name().equals(n)), "visible");
        h.assertTrue(ws.travel(p, n, true) == fr.eriniumgroup.skyzer.essentials.warp.WarpService.TravelResult.NO_PERMISSION, "autorisé");
        ws.remove(n);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void soldeInsuffisantAnnule(GameTestHelper h) {
        ServerPlayer p = TestPlayers.join(h, name("Wi"));
        TeleportService.resetForTests();
        var ws = fr.eriniumgroup.skyzer.essentials.warp.WarpService.get();
        String n = "cher_" + Integer.toString(new java.util.Random().nextInt(100000), 36);
        ws.put(warp(p, n, 99_999_999, true, 5));
        h.assertTrue(ws.travel(p, n, true) == fr.eriniumgroup.skyzer.essentials.warp.WarpService.TravelResult.NOT_ENOUGH_MONEY, "accepté sans argent");
        h.assertTrue(!TeleportService.isPending(p.getUUID()), "attente lancée");
        ws.remove(n);
        h.succeed();
    }

    // ---- Tpa (tâche 7) ----

    private static void cmd(ServerPlayer p, String c) {
        p.server.getCommands().performPrefixedCommand(p.createCommandSourceStack(), c);
    }

    @GameTest(template = "empty3x3x3", timeoutTicks = 300)
    public static void tpaAccepteTeleporteLeDemandeur(GameTestHelper h) {
        String na = name("Ta"), nb = name("Tb");
        ServerPlayer a = TestPlayers.join(h, na), b = TestPlayers.join(h, nb);
        TeleportService.resetForTests();
        fr.eriniumgroup.skyzer.essentials.tpa.TpaService.resetForTests();
        h.runAfterDelay(10, () -> {
            b.teleportTo(h.getLevel(), a.getX() + 30, a.getY(), a.getZ(), 0, 0);
            h.runAfterDelay(10, () -> {
                cmd(a, "tpa " + nb);
                cmd(b, "tpaccept");
                h.runAfterDelay(75, () -> {
                    h.assertTrue(a.position().distanceTo(b.position()) < 2, "distance " + a.position().distanceTo(b.position()));
                    h.succeed();
                });
            });
        });
    }

    @GameTest(template = "empty3x3x3", timeoutTicks = 300)
    public static void tpahereDeplaceLaCible(GameTestHelper h) {
        String na = name("Ha"), nb = name("Hb");
        ServerPlayer a = TestPlayers.join(h, na), b = TestPlayers.join(h, nb);
        TeleportService.resetForTests();
        fr.eriniumgroup.skyzer.essentials.tpa.TpaService.resetForTests();
        h.runAfterDelay(10, () -> {
            b.teleportTo(h.getLevel(), a.getX() + 30, a.getY(), a.getZ(), 0, 0);
            h.runAfterDelay(10, () -> {
                cmd(a, "tpahere " + nb);
                cmd(b, "tpaccept " + na);
                h.runAfterDelay(75, () -> {
                    h.assertTrue(a.position().distanceTo(b.position()) < 2, "distance " + a.position().distanceTo(b.position()));
                    h.succeed();
                });
            });
        });
    }

    @GameTest(template = "empty3x3x3", timeoutTicks = 200)
    public static void tpdenyNeTeleportePas(GameTestHelper h) {
        String na = name("Da"), nb = name("Db");
        ServerPlayer a = TestPlayers.join(h, na), b = TestPlayers.join(h, nb);
        TeleportService.resetForTests();
        fr.eriniumgroup.skyzer.essentials.tpa.TpaService.resetForTests();
        h.runAfterDelay(10, () -> {
            b.teleportTo(h.getLevel(), a.getX() + 30, a.getY(), a.getZ(), 0, 0);
            h.runAfterDelay(10, () -> {
                var start = a.position();
                cmd(a, "tpa " + nb);
                cmd(b, "tpdeny");
                h.runAfterDelay(80, () -> {
                    h.assertTrue(a.position().distanceTo(start) < 0.5, "téléporté malgré le refus");
                    h.assertTrue(fr.eriniumgroup.skyzer.essentials.tpa.TpaService.find(a.server, b.getUUID(), null).isEmpty(), "demande restée");
                    h.succeed();
                });
            });
        });
    }

    // ---- Back (tâche 8) ----

    @GameTest(template = "empty3x3x3", timeoutTicks = 400)
    public static void backApresTeleportation(GameTestHelper h) {
        ServerPlayer p = TestPlayers.join(h, name("Bk"));
        TeleportService.resetForTests();
        h.runAfterDelay(15, () -> {
            var start = p.position();
            TeleportService.start(p, away(p, 25), "bk1", true);
            h.runAfterDelay(75, () -> {
                cmd(p, "back");
                h.runAfterDelay(75, () -> {
                    h.assertTrue(p.position().distanceTo(start) < 1.5, "pas revenu : " + p.position());
                    h.succeed();
                });
            });
        });
    }

    @GameTest(template = "empty3x3x3")
    public static void backSansPositionRefuse(GameTestHelper h) {
        ServerPlayer p = TestPlayers.join(h, name("Bn"));
        TeleportService.resetForTests();
        cmd(p, "back");
        h.assertTrue(!TeleportService.isPending(p.getUUID()), "attente lancée sans position");
        h.succeed();
    }

    // ---- Rtp (tâche 9) ----

    @GameTest(template = "empty3x3x3", timeoutTicks = 12000)
    public static void rtpArriveSurUnSolSec(GameTestHelper h) {
        ServerPlayer p = TestPlayers.join(h, name("Rt"));
        var min = fr.eriniumgroup.skyzer.essentials.EssentialsConfig.RTP_MIN_RADIUS;
        var max = fr.eriniumgroup.skyzer.essentials.EssentialsConfig.RTP_MAX_RADIUS;
        min.set(200);
        max.set(300);
        fr.eriniumgroup.skyzer.essentials.rtp.RtpService.find(p, h.getLevel()).thenAccept(o -> h.getLevel().getServer().execute(() -> {
            min.set(500);
            max.set(5000);
            if (o.isEmpty()) {
                h.fail("aucun point trouvé");
                return;
            }
            var v = o.get().pos();
            var feet = net.minecraft.core.BlockPos.containing(v);
            var lvl = h.getLevel();
            h.assertTrue(lvl.getFluidState(feet).isEmpty() && lvl.getFluidState(feet.below()).isEmpty(), "liquide en " + feet);
            h.assertTrue(lvl.getBlockState(feet.below()).isFaceSturdy(lvl, feet.below(), net.minecraft.core.Direction.UP), "sol non solide en " + feet);
            h.succeed();
        }));
    }

    @GameTest(template = "empty3x3x3")
    public static void rtpRefuseDimensionNonAutorisee(GameTestHelper h) {
        ServerPlayer p = TestPlayers.join(h, name("Rd"));
        var dims = fr.eriniumgroup.skyzer.essentials.EssentialsConfig.RTP_DIMENSIONS;
        var old = dims.get();
        dims.set(java.util.List.of("minecraft:the_end"));
        var r = fr.eriniumgroup.skyzer.essentials.rtp.RtpService.find(p, h.getLevel());
        dims.set(old);
        h.assertTrue(r.isDone() && r.join().isEmpty(), "dimension acceptée");
        h.succeed();
    }

    // ---- Messages privés et ignore (tâche 10) ----

    private static boolean got(ServerPlayer p, String text) {
        return TestPlayers.systemMessages(p).stream().anyMatch(c -> c.getString().contains(text));
    }

    @GameTest(template = "empty3x3x3")
    public static void msgArrive(GameTestHelper h) {
        ServerPlayer a = TestPlayers.join(h, name("Ma")), b = TestPlayers.join(h, name("Mb"));
        TestPlayers.systemMessages(b);
        cmd(a, "msg " + b.getGameProfile().getName() + " bonjour");
        h.assertTrue(got(b, "bonjour"), "message non reçu");
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void ignoreBloque(GameTestHelper h) {
        ServerPlayer a = TestPlayers.join(h, name("Ia")), b = TestPlayers.join(h, name("Ib"));
        cmd(b, "ignore " + a.getGameProfile().getName());
        TestPlayers.systemMessages(a);
        TestPlayers.systemMessages(b);
        cmd(a, "msg " + b.getGameProfile().getName() + " secret");
        h.assertTrue(!got(b, "secret"), "message reçu malgré l'ignore");
        h.assertTrue(got(a, "secret"), "confirmation absente chez l'émetteur");
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void rRepondAuDernier(GameTestHelper h) {
        ServerPlayer a = TestPlayers.join(h, name("Ra")), b = TestPlayers.join(h, name("Rb"));
        cmd(a, "msg " + b.getGameProfile().getName() + " salut");
        TestPlayers.systemMessages(a);
        cmd(b, "r coucou");
        h.assertTrue(got(a, "coucou"), "réponse non reçue");
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void staffNonIgnorable(GameTestHelper h) {
        ServerPlayer a = TestPlayers.join(h, name("Sa")), s = TestPlayers.join(h, name("Ss"));
        TestPlayers.op(s);
        cmd(a, "ignore " + s.getGameProfile().getName());
        h.assertTrue(!fr.eriniumgroup.skyzer.essentials.chat.IgnoreService.get(a.server).isIgnoring(a.getUUID(), s.getUUID()), "staff ignoré");
        h.succeed();
    }

    // ---- Nick (tâche 11) ----

    @GameTest(template = "empty3x3x3")
    public static void nickPseudoDUnAutreRefuse(GameTestHelper h) {
        ServerPlayer a = TestPlayers.join(h, name("Na")), b = TestPlayers.join(h, name("Nb"));
        cmd(a, "nick " + b.getGameProfile().getName().toLowerCase());
        h.assertTrue(fr.eriniumgroup.skyzer.essentials.nick.NickService.get(a.server).rawNick(a.getUUID()).isEmpty(), "pseudo d'un autre accepté");
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void nickLibreAccepte(GameTestHelper h) {
        ServerPlayer a = TestPlayers.join(h, name("Nc"));
        String nick = "Zz" + Integer.toString(new java.util.Random().nextInt(100000), 36);
        cmd(a, "nick " + nick);
        h.assertTrue(fr.eriniumgroup.skyzer.essentials.nick.NickService.get(a.server).rawNick(a.getUUID()).orElse("").equals(nick), "pseudo non enregistré");
        cmd(a, "nick off");
        h.assertTrue(fr.eriniumgroup.skyzer.essentials.nick.NickService.get(a.server).rawNick(a.getUUID()).isEmpty(), "pseudo non retiré");
        h.succeed();
    }

    // ---- Utilitaires (tâche 12) ----

    @GameTest(template = "empty3x3x3")
    public static void hatEchange(GameTestHelper h) {
        ServerPlayer p = TestPlayers.join(h, name("Ht"));
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.STONE));
        cmd(p, "hat");
        h.assertTrue(p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).is(net.minecraft.world.item.Items.STONE), "casque");
        h.assertTrue(p.getMainHandItem().isEmpty(), "main");
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", timeoutTicks = 60)
    public static void craftResteOuvert(GameTestHelper h) {
        ServerPlayer p = TestPlayers.join(h, name("Cr"));
        cmd(p, "craft");
        h.runAfterDelay(5, () -> {
            h.assertTrue(p.containerMenu instanceof fr.eriniumgroup.skyzer.essentials.util.PortableCraftingMenu, "menu : " + p.containerMenu);
            p.closeContainer();
            h.succeed();
        });
    }

    @GameTest(template = "empty3x3x3")
    public static void nearTrieEtFiltre(GameTestHelper h) {
        ServerPlayer a = TestPlayers.join(h, name("Nr")), b = TestPlayers.join(h, name("Ns")), c = TestPlayers.join(h, name("Nt"));
        b.teleportTo(h.getLevel(), a.getX() + 10, a.getY(), a.getZ(), 0, 0);
        c.teleportTo(h.getLevel(), a.getX() + 5, a.getY(), a.getZ(), 0, 0);
        var list = fr.eriniumgroup.skyzer.essentials.util.UtilityCommands.nearby(a, 200, false);
        h.assertTrue(list.contains(b) && list.contains(c) && list.indexOf(c) < list.indexOf(b), "tri : " + list);
        fr.eriniumgroup.skyzer.essentials.util.Hidden.set(c.getUUID(), true);
        h.assertTrue(!fr.eriniumgroup.skyzer.essentials.util.UtilityCommands.nearby(a, 200, false).contains(c), "invisible listé");
        h.assertTrue(fr.eriniumgroup.skyzer.essentials.util.UtilityCommands.nearby(a, 200, true).contains(c), "staff ne le voit pas");
        fr.eriniumgroup.skyzer.essentials.util.Hidden.set(c.getUUID(), false);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void seenEtPlaytimeHorsLigne(GameTestHelper h) {
        String n = name("Se");
        ServerPlayer a = TestPlayers.join(h, n), b = TestPlayers.join(h, name("Sf"));
        TestPlayers.leave(a);
        TestPlayers.systemMessages(b);
        cmd(b, "seen " + n);
        h.assertTrue(got(b, n), "seen muet");
        cmd(b, "playtime " + n);
        h.assertTrue(got(b, n), "playtime muet");
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", timeoutTicks = 60)
    public static void trashDetruitALaFermeture(GameTestHelper h) {
        ServerPlayer p = TestPlayers.join(h, name("Tr"));
        cmd(p, "trash");
        h.runAfterDelay(5, () -> {
            h.assertTrue(p.containerMenu instanceof fr.eriniumgroup.skyzer.essentials.util.TrashMenu, "menu : " + p.containerMenu);
            var m = (fr.eriniumgroup.skyzer.essentials.util.TrashMenu) p.containerMenu;
            m.getSlot(0).set(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.STONE, 16));
            p.closeContainer();
            h.assertTrue(m.trash().isEmpty(), "corbeille non vidée");
            boolean stone = false;
            for (var s : p.getInventory().items) {
                stone |= s.is(net.minecraft.world.item.Items.STONE);
            }
            h.assertTrue(!stone, "pierre retrouvée dans l'inventaire");
            h.succeed();
        });
    }

    // ---- Kits (tâche 13) ----

    private static fr.eriniumgroup.skyzer.essentials.kit.Kit kit(String id, long cooldown, boolean allowed) {
        return new fr.eriniumgroup.skyzer.essentials.kit.Kit(id, java.util.Map.of("fr_fr", id), new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.CHEST),
                java.util.List.of(new fr.eriniumgroup.skyzer.economy.reward.ItemReward(new ResourceLocation("minecraft:bread"), 16, java.util.Optional.empty())),
                cooldown, allowed, false, 100);
    }

    private static int bread(ServerPlayer p) {
        int n = 0;
        for (var s : p.getInventory().items) {
            if (s.is(net.minecraft.world.item.Items.BREAD)) {
                n += s.getCount();
            }
        }
        return n;
    }

    @GameTest(template = "empty3x3x3")
    public static void kitDeDepartDonneUneFois(GameTestHelper h) throws java.io.IOException {
        if (fr.eriniumgroup.skyzer.essentials.kit.KitService.kit("depart").isEmpty()) {
            fr.eriniumgroup.skyzer.essentials.kit.KitService.put(kit("depart", -1, true));
        }
        TestPlayers.starterKit = true;
        ServerPlayer p;
        try {
            p = TestPlayers.join(h, name("Kd"));
        } finally {
            TestPlayers.starterKit = false;
        }
        int first = bread(p);
        h.assertTrue(first >= 16, "pains reçus : " + first);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(new fr.eriniumgroup.skyzer.sceau.SceauAuthenticatedEvent(p, false, false, false));
        h.assertTrue(bread(p) == first, "second don");
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void kitSansPermissionRefuse(GameTestHelper h) throws java.io.IOException {
        ServerPlayer p = TestPlayers.join(h, name("Kp"));
        String id = "ferme_" + Integer.toString(new java.util.Random().nextInt(100000), 36);
        fr.eriniumgroup.skyzer.essentials.kit.KitService.put(kit(id, 0, false));
        var r = fr.eriniumgroup.skyzer.essentials.kit.KitService.get(p.server).claim(p, id);
        fr.eriniumgroup.skyzer.essentials.kit.KitService.delete(id);
        h.assertTrue(r == fr.eriniumgroup.skyzer.essentials.kit.KitService.ClaimResult.NO_PERMISSION, "résultat : " + r);
        h.assertTrue(bread(p) == 0, "pain reçu");
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void kitDelaiRestant(GameTestHelper h) throws java.io.IOException {
        ServerPlayer p = TestPlayers.join(h, name("Kc"));
        String id = "delai_" + Integer.toString(new java.util.Random().nextInt(100000), 36);
        fr.eriniumgroup.skyzer.essentials.kit.KitService.put(kit(id, 3600, true));
        var svc = fr.eriniumgroup.skyzer.essentials.kit.KitService.get(p.server);
        var a = svc.claim(p, id);
        var b = svc.claim(p, id);
        fr.eriniumgroup.skyzer.essentials.kit.KitService.delete(id);
        h.assertTrue(a == fr.eriniumgroup.skyzer.essentials.kit.KitService.ClaimResult.OK, "premier : " + a);
        h.assertTrue(b == fr.eriniumgroup.skyzer.essentials.kit.KitService.ClaimResult.COOLDOWN, "second : " + b);
        h.succeed();
    }

    // ---- Modération (tâche 14) ----

    private static void console(ServerPlayer any, String c) {
        any.server.getCommands().performPrefixedCommand(any.server.createCommandSourceStack(), c);
    }

    @GameTest(template = "empty3x3x3")
    public static void tempbanEcritLaListeVanilla(GameTestHelper h) {
        ServerPlayer t = TestPlayers.join(h, name("Tb"));
        var profile = t.getGameProfile();
        console(t, "tempban " + profile.getName() + " 2h grief");
        var bans = t.server.getPlayerList().getBans();
        h.assertTrue(bans.isBanned(profile), "pas banni");
        var e = bans.get(profile);
        long left = e.getExpires().getTime() - System.currentTimeMillis();
        bans.remove(profile);
        h.assertTrue(Math.abs(left - 7_200_000L) < 3000, "expiration : " + left);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void banAvecIpEtUnban(GameTestHelper h) {
        ServerPlayer t = TestPlayers.join(h, name("Bi"));
        var profile = t.getGameProfile();
        String ip = fr.eriniumgroup.skyzer.essentials.player.PlayerRecords.get(t.server).byId(t.getUUID()).orElseThrow().lastIp();
        h.assertTrue(!ip.isEmpty(), "IP non enregistrée");
        console(t, "ban " + profile.getName() + " ip test");
        h.assertTrue(t.server.getPlayerList().getIpBans().isBanned(ip), "IP non bannie : " + ip);
        console(t, "unban " + profile.getName());
        h.assertTrue(!t.server.getPlayerList().getBans().isBanned(profile), "profil toujours banni");
        h.assertTrue(!t.server.getPlayerList().getIpBans().isBanned(ip), "IP toujours bannie");
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void banDUnInconnuRefuse(GameTestHelper h) {
        ServerPlayer a = TestPlayers.join(h, name("Bu"));
        String n = "Inconnu" + Integer.toString(new java.util.Random().nextInt(100000), 36);
        console(a, "ban " + n);
        h.assertTrue(a.server.getPlayerList().getBans().getEntries().stream().noneMatch(e -> e.getDisplayName().getString().equals(n)), "profil inventé");
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void muteBloqueLesMessages(GameTestHelper h) {
        ServerPlayer a = TestPlayers.join(h, name("Mu")), b = TestPlayers.join(h, name("Mw"));
        console(a, "mute " + a.getGameProfile().getName() + " spam");
        h.assertTrue(fr.eriniumgroup.skyzer.essentials.sanction.SanctionService.get(a.server).activeMute(a.getUUID(), System.currentTimeMillis()).isPresent(), "mute absent");
        TestPlayers.systemMessages(b);
        cmd(a, "msg " + b.getGameProfile().getName() + " coucou");
        h.assertTrue(!got(b, "coucou"), "message passé malgré le mute");
        console(a, "unmute " + a.getGameProfile().getName());
        h.assertTrue(fr.eriniumgroup.skyzer.essentials.sanction.SanctionService.get(a.server).activeMute(a.getUUID(), System.currentTimeMillis()).isEmpty(), "mute resté");
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", timeoutTicks = 100)
    public static void muteExpire(GameTestHelper h) throws InterruptedException {
        ServerPlayer a = TestPlayers.join(h, name("Me"));
        var svc = fr.eriniumgroup.skyzer.essentials.sanction.SanctionService.get(a.server);
        svc.add(fr.eriniumgroup.skyzer.essentials.sanction.SanctionType.MUTE, a.getUUID(), "x", "t", "r", System.currentTimeMillis() + 30, null);
        h.assertTrue(svc.activeMute(a.getUUID(), System.currentTimeMillis()).isPresent(), "mute absent");
        Thread.sleep(80);
        h.assertTrue(svc.activeMute(a.getUUID(), System.currentTimeMillis()).isEmpty(), "mute non expiré");
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", timeoutTicks = 100)
    public static void freezeImmobilise(GameTestHelper h) {
        ServerPlayer a = TestPlayers.join(h, name("Fz"));
        h.runAfterDelay(10, () -> {
            var start = a.position();
            console(a, "freeze " + a.getGameProfile().getName());
            a.teleportTo(h.getLevel(), start.x + 6, start.y, start.z, 0, 0);
            h.runAfterDelay(5, () -> {
                h.assertTrue(a.position().distanceTo(start) < 0.5, "pas ramené : " + a.position());
                console(a, "freeze " + a.getGameProfile().getName());
                h.assertTrue(!fr.eriniumgroup.skyzer.essentials.sanction.SanctionService.get(a.server).isFrozen(a.getUUID()), "toujours figé");
                h.succeed();
            });
        });
    }

    // ---- Inspection (tâche 15) ----

    @GameTest(template = "empty3x3x3")
    public static void vanishPasSuivi(GameTestHelper h) {
        ServerPlayer a = TestPlayers.join(h, name("Va")), b = TestPlayers.join(h, name("Vb")), c = TestPlayers.join(h, name("Vc"));
        TestPlayers.op(a);
        TestPlayers.op(c);
        cmd(a, "vanish");
        h.assertTrue(fr.eriniumgroup.skyzer.essentials.util.Hidden.isHidden(a), "pas invisible");
        h.assertTrue(!a.broadcastToPlayer(b), "suivi par un joueur");
        h.assertTrue(a.broadcastToPlayer(c), "non suivi par le staff");
        cmd(a, "vanish");
        h.assertTrue(a.broadcastToPlayer(b), "toujours caché");
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void godAnnuleLesDegats(GameTestHelper h) {
        ServerPlayer a = TestPlayers.join(h, name("Gd"));
        TestPlayers.op(a);
        cmd(a, "god");
        h.assertTrue(a.getAbilities().invulnerable, "pas invulnérable");
        float before = a.getHealth();
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(new net.minecraftforge.event.entity.living.LivingAttackEvent(a, h.getLevel().damageSources().generic(), 5f));
        cmd(a, "god");
        h.assertTrue(a.getHealth() == before, "dégâts reçus");
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void flyPersisteALaReapparition(GameTestHelper h) {
        ServerPlayer a = TestPlayers.join(h, name("Fl"));
        TestPlayers.op(a);
        a.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        cmd(a, "fly");
        h.assertTrue(a.getAbilities().mayfly, "vol non activé");
        a.getAbilities().mayfly = false;
        fr.eriniumgroup.skyzer.essentials.inspect.InspectEvents.reapply(a);
        h.assertTrue(a.getAbilities().mayfly, "vol non réappliqué");
        cmd(a, "fly");
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void healRetireLesEffetsNegatifs(GameTestHelper h) {
        ServerPlayer a = TestPlayers.join(h, name("Hl"));
        TestPlayers.op(a);
        a.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.POISON, 600));
        a.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED, 600));
        a.setHealth(3f);
        cmd(a, "heal");
        h.assertTrue(a.getHealth() == a.getMaxHealth(), "santé");
        h.assertTrue(!a.hasEffect(net.minecraft.world.effect.MobEffects.POISON), "poison resté");
        h.assertTrue(a.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED), "effet bénéfique retiré");
        h.succeed();
    }

    // ---- Monde (tâche 16) ----

    @GameTest(template = "empty3x3x3")
    public static void broadcastPosteLEvenement(GameTestHelper h) {
        ServerPlayer a = TestPlayers.join(h, name("Bc"));
        String[] got = {null};
        java.util.function.Consumer<fr.eriniumgroup.skyzer.essentials.world.BroadcastEvent> l = e -> got[0] = e.message().getString();
        net.minecraftforge.eventbus.api.IEventBus bus = net.minecraftforge.common.MinecraftForge.EVENT_BUS;
        bus.addListener(l);
        try {
            console(a, "broadcast &cBonjour tout le monde");
        } finally {
            bus.unregister(l);
        }
        h.assertTrue(got[0] != null && got[0].contains("Bonjour tout le monde"), "événement : " + got[0]);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void sudoExecuteCommeLaCible(GameTestHelper h) {
        ServerPlayer a = TestPlayers.join(h, name("Sd"));
        console(a, "sudo " + a.getGameProfile().getName() + " sethome atelier");
        h.assertTrue(fr.eriniumgroup.skyzer.essentials.home.HomeData.get(a.server).get(a.getUUID(), "atelier").isPresent(), "home absent");
        h.succeed();
    }

    /** Un membre du staff n'agit ni par un administrateur, ni sur lui, même déconnecté. */
    @GameTest(template = "empty3x3x3")
    public static void staffSansPriseSurUnAdministrateur(GameTestHelper h) {
        ServerPlayer admin = TestPlayers.join(h, name("Ad")), staff = TestPlayers.join(h, name("St")), joueur = TestPlayers.join(h, name("Jo"));
        var ops = admin.server.getPlayerList().getOps();
        var profil = admin.getGameProfile();
        try {
            ops.add(new net.minecraft.server.players.ServerOpListEntry(profil, 4, false));
            TestPlayers.op(staff);
            cmd(staff, "sudo " + profil.getName() + " op " + joueur.getGameProfile().getName());
            h.assertTrue(ops.get(joueur.getGameProfile()) == null, "/sudo a servi à prendre les droits d'un administrateur");
            cmd(staff, "sudo " + joueur.getGameProfile().getName() + " sethome cabane");
            h.assertTrue(fr.eriniumgroup.skyzer.essentials.home.HomeData.get(staff.server).get(joueur.getUUID(), "cabane").isPresent(), "/sudo refusé sur un joueur");
            admin.server.getPlayerList().remove(admin);
            cmd(staff, "tempban " + profil.getName() + " 2h test");
            boolean banni = staff.server.getPlayerList().getBans().isBanned(profil);
            staff.server.getPlayerList().getBans().remove(profil);
            h.assertTrue(!banni, "un administrateur déconnecté a été banni");
        } finally {
            ops.remove(profil);
            TestPlayers.leave(staff);
            TestPlayers.leave(joueur);
        }
        h.succeed();
    }

    // ---- Invsee (tâche 15) ----

    @GameTest(template = "empty3x3x3", timeoutTicks = 60)
    public static void invseeLectureSeule(GameTestHelper h) {
        ServerPlayer staff = TestPlayers.join(h, name("Is")), t = TestPlayers.join(h, name("It"));
        TestPlayers.op(staff);
        t.getInventory().setItem(9, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND, 3));
        cmd(staff, "invsee " + t.getGameProfile().getName());
        h.runAfterDelay(5, () -> {
            h.assertTrue(staff.containerMenu instanceof fr.eriniumgroup.skyzer.essentials.inspect.InvseeMenu, "menu : " + staff.containerMenu);
            var m = staff.containerMenu;
            m.clicked(0, 0, net.minecraft.world.inventory.ClickType.PICKUP, staff);
            h.assertTrue(t.getInventory().getItem(9).getCount() == 3, "objet pris sans permission");
            h.assertTrue(m.getCarried().isEmpty(), "objet porté");
            staff.closeContainer();
            h.succeed();
        });
    }

    @GameTest(template = "empty3x3x3")
    public static void warpCreeVisibleDansLEcran(GameTestHelper h) {
        ServerPlayer a = TestPlayers.join(h, name("Wv"));
        TestPlayers.op(a);
        String n = "vis" + Integer.toString(new java.util.Random().nextInt(100000), 36);
        cmd(a, "setwarp " + n + " 10");
        h.assertTrue(fr.eriniumgroup.skyzer.essentials.warp.WarpService.get().get(n).isPresent(), "warp non créé");
        h.assertTrue(fr.eriniumgroup.skyzer.essentials.warp.WarpService.get().visibleTo(a).stream().anyMatch(w -> w.name().equals(n)), "warp invisible pour le joueur");
        fr.eriniumgroup.skyzer.essentials.warp.WarpService.get().remove(n);
        h.succeed();
    }
}
