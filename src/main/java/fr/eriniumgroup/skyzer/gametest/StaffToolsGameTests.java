package fr.eriniumgroup.skyzer.gametest;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.essentials.afk.AfkService;
import fr.eriniumgroup.skyzer.essentials.combat.CombatLinger;
import fr.eriniumgroup.skyzer.essentials.combat.CombatTag;
import fr.eriniumgroup.skyzer.essentials.inspect.FlagsData;
import fr.eriniumgroup.skyzer.essentials.inspect.OfflineBag;
import fr.eriniumgroup.skyzer.essentials.kit.KitService;
import fr.eriniumgroup.skyzer.essentials.nick.NickService;
import fr.eriniumgroup.skyzer.essentials.player.PlayerRecords;
import fr.eriniumgroup.skyzer.essentials.report.ReportService;
import fr.eriniumgroup.skyzer.essentials.sanction.SanctionService;
import fr.eriniumgroup.skyzer.essentials.teleport.SafeLanding;
import fr.eriniumgroup.skyzer.essentials.teleport.TeleportService;
import fr.eriniumgroup.skyzer.essentials.teleport.TeleportTarget;
import fr.eriniumgroup.skyzer.essentials.tpa.TpaPrefs;
import fr.eriniumgroup.skyzer.essentials.tpa.TpaService;
import fr.eriniumgroup.skyzer.essentials.warp.Warp;
import fr.eriniumgroup.skyzer.essentials.warp.WarpService;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

/** Téléportations sûres, combat, demandes, kits, surnoms et outils du staff. */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class StaffToolsGameTests {

    private static final String T = "empty3x3x3";

    private StaffToolsGameTests() {}

    private static String name(String p) {
        return p + Integer.toString(new java.util.Random().nextInt(1_000_000), 36);
    }

    private static void cmd(ServerPlayer p, String c) {
        p.server.getCommands().performPrefixedCommand(p.createCommandSourceStack(), c);
    }

    private static void console(ServerPlayer p, String c) {
        p.server.getCommands().performPrefixedCommand(p.server.createCommandSourceStack(), c);
    }

    private static boolean got(ServerPlayer p, String part) {
        return TestPlayers.systemMessages(p).stream().map(Component::getString).anyMatch(s -> s.contains(part));
    }

    /** Sol de pierre 9 × 9 loin des autres essais ; rend la case des pieds au centre. */
    private static BlockPos floor(GameTestHelper h, int x) {
        ServerLevel level = h.getLevel();
        BlockPos c = new BlockPos(x, 120, 90_008);
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-4, -1, -4), c.offset(4, 4, 4))) {
            level.setBlock(p, (p.getY() < c.getY() ? Blocks.STONE : Blocks.AIR).defaultBlockState(), 2);
        }
        return c;
    }

    @GameTest(template = T, batch = "a2Arrivee")
    public static void arriveeDangereuseDecalee(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos c = floor(h, 90_008);
        Vec3 at = Vec3.atBottomCenterOf(c);
        h.assertTrue(SafeLanding.find(level, at, false).orElseThrow().equals(at), "un endroit sûr est gardé tel quel");
        level.setBlock(c, Blocks.LAVA.defaultBlockState(), 2);
        Vec3 aside = SafeLanding.find(level, at, false).orElseThrow();
        h.assertTrue(!BlockPos.containing(aside).equals(c) && aside.distanceTo(at) < 4, "décalage : " + aside);
        level.setBlock(c, Blocks.AIR.defaultBlockState(), 2);
        h.assertTrue(SafeLanding.find(level, at.add(0, 30, 0), false).orElseThrow().distanceTo(at) < 0.1, "la chute finit au sol");
        h.assertTrue(SafeLanding.find(level, at.add(0, 30, 0), true).orElseThrow().y > c.getY() + 29, "qui vole reste en l'air");
        h.assertTrue(SafeLanding.find(level, new Vec3(90_500.5, 250, 90_500.5), false).map(v -> v.y).orElse(0.0) < 250, "le vide n'est pas une arrivée");
        h.succeed();
    }

    @GameTest(template = T, batch = "a2Cible", timeoutTicks = 300)
    public static void demandeSuitLeJoueur(GameTestHelper h) {
        ServerPlayer a = TestPlayers.join(h, name("Da")), b = TestPlayers.join(h, name("Db"));
        TeleportService.resetForTests();
        TpaService.resetForTests();
        BlockPos c = floor(h, 90_040);
        h.runAfterDelay(10, () -> {
            cmd(a, "tpa " + b.getGameProfile().getName());
            cmd(b, "tpaccept");
            h.runAfterDelay(20, () -> b.teleportTo(h.getLevel(), c.getX() + 0.5, c.getY(), c.getZ() + 0.5, 0, 0));
            h.runAfterDelay(80, () -> {
                double d = a.position().distanceTo(Vec3.atBottomCenterOf(c));
                TestPlayers.leave(a);
                TestPlayers.leave(b);
                h.assertTrue(d < 2, "arrivé là où il était, pas où il est : " + d);
                h.succeed();
            });
        });
    }

    @GameTest(template = T, batch = "a2Refus")
    public static void demandesFermeesEtAnnulees(GameTestHelper h) {
        ServerPlayer a = TestPlayers.join(h, name("Ra")), b = TestPlayers.join(h, name("Rb"));
        TeleportService.resetForTests();
        TpaService.resetForTests();
        String nb = b.getGameProfile().getName();
        cmd(b, "tptoggle");
        cmd(a, "tpa " + nb);
        h.assertTrue(TpaPrefs.get(a.server).refuses(b.getUUID()) && TpaService.find(a.server, b.getUUID(), null).isEmpty(), "demande passée malgré le refus");
        cmd(b, "tptoggle");
        cmd(a, "tpa " + nb);
        h.assertTrue(TpaService.find(a.server, b.getUUID(), null).isPresent(), "demande perdue");
        cmd(a, "tpcancel");
        h.assertTrue(TpaService.find(a.server, b.getUUID(), null).isEmpty(), "demande encore là");
        TestPlayers.leave(a);
        TestPlayers.leave(b);
        h.succeed();
    }

    @GameTest(template = T, batch = "a2Combat")
    public static void combatRetientLaTeleportation(GameTestHelper h) {
        ServerPlayer a = TestPlayers.join(h, name("Ca")), b = TestPlayers.join(h, name("Cb"));
        TeleportService.resetForTests();
        a.server.setPvpAllowed(true); // le serveur d'essai le coupe par défaut
        // un joueur qui vient d'entrer est invulnérable trois secondes
        net.minecraftforge.fml.util.ObfuscationReflectionHelper.setPrivateValue(ServerPlayer.class, b, 0, "f_8921_");
        b.hurt(h.getLevel().damageSources().playerAttack(a), 1);
        boolean both = CombatTag.holds(a) && CombatTag.holds(b);
        TeleportService.start(a, new TeleportTarget(a.level().dimension(), a.position().add(9, 0, 0), 0, 0), "a2", false);
        boolean stopped = !TeleportService.isPending(a.getUUID());
        CombatTag.clear(a.getUUID());
        CombatTag.clear(b.getUUID());
        TestPlayers.leave(a);
        TestPlayers.leave(b);
        h.assertTrue(both, "un coup ne marque pas les deux joueurs");
        h.assertTrue(stopped, "téléportation permise en combat");
        h.succeed();
    }

    @GameTest(template = T, batch = "a2Fuite", timeoutTicks = 100)
    public static void fuiteLaisseLeCorps(GameTestHelper h) {
        ServerPlayer p = TestPlayers.join(h, name("Fu"));
        var list = p.server.getPlayerList();
        Component quit = Component.translatable("disconnect.endOfStream");
        CombatTag.tag(p);
        p.connection.onDisconnect(quit);
        h.assertTrue(list.getPlayer(p.getUUID()) == p && CombatLinger.isGhost(p), "le corps a disparu");
        p.getInventory().add(new ItemStack(Items.DIAMOND, 3));
        h.runAfterDelay(5, () -> {
            h.assertTrue(CombatLinger.isGhost(p), "parti trop tôt");
            p.kill();
            h.runAfterDelay(3, () -> {
                h.assertTrue(list.getPlayer(p.getUUID()) == null && !CombatLinger.isGhost(p), "le mort est resté");
                CombatTag.clear(p.getUUID());
                TestPlayers.leave(p);
                h.succeed();
            });
        });
    }

    @GameTest(template = T, batch = "a2Retour")
    public static void retourOuCalmeLibereLeCorps(GameTestHelper h) {
        ServerPlayer p = TestPlayers.join(h, name("Re"));
        var list = p.server.getPlayerList();
        Component quit = Component.translatable("disconnect.endOfStream");
        CombatTag.tag(p);
        p.connection.onDisconnect(quit);
        // ce que fait le jeu quand le même joueur se reconnecte
        p.connection.disconnect(Component.translatable("multiplayer.disconnect.duplicate_login"));
        h.assertTrue(list.getPlayer(p.getUUID()) == null, "le retour ne libère pas le corps");
        CombatTag.clear(p.getUUID());
        ServerPlayer calm = TestPlayers.join(h, name("Rc"));
        calm.connection.onDisconnect(quit);
        h.assertTrue(list.getPlayer(calm.getUUID()) == null, "corps gardé sans combat");
        h.succeed();
    }

    @GameTest(template = T, batch = "a2Kit")
    public static void kitNeufPrive(GameTestHelper h) {
        ServerPlayer p = TestPlayers.join(h, name("Ki"));
        String id = "essai_a2";
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND));
        TestPlayers.op(p);
        cmd(p, "skz kit save " + id);
        TestPlayers.op(p);
        boolean made = KitService.kit(id).isPresent();
        p.server.getPlayerList().getOps().remove(p.getGameProfile());
        boolean hidden = made && !KitService.allowed(p, KitService.kit(id).get());
        console(p, "skz kit public " + id + " true");
        boolean shown = made && KitService.allowed(p, KitService.kit(id).get());
        try {
            KitService.delete(id);
        } catch (java.io.IOException e) {
            h.fail(e.toString());
        }
        TestPlayers.leave(p);
        h.assertTrue(made, "kit non créé");
        h.assertTrue(hidden, "un kit neuf est ouvert à tous");
        h.assertTrue(shown, "/skz kit public sans effet");
        h.succeed();
    }

    @GameTest(template = T, batch = "a2Surnom")
    public static void surnomUniqueEtRealname(GameTestHelper h) {
        ServerPlayer a = TestPlayers.join(h, name("Na")), b = TestPlayers.join(h, name("Nb"));
        TestPlayers.op(a);
        TestPlayers.op(b);
        String nick = name("Su");
        NickService svc = NickService.get(a.server);
        TestPlayers.systemMessages(a);
        cmd(a, "nick &c" + nick);
        h.assertTrue(got(a, "color codes") && svc.holders(nick).isEmpty(), "le « & » n'arrive pas jusqu'à la commande");
        cmd(a, "nick " + nick);
        h.assertTrue(svc.holders("&c" + nick).isEmpty() && svc.holders(nick).equals(java.util.List.of(a.getUUID())), "surnom refusé : " + svc.holders(nick));
        cmd(b, "nick " + nick.toLowerCase());
        h.assertTrue(svc.holders(nick).size() == 1, "surnom pris deux fois");
        TestPlayers.systemMessages(b);
        cmd(b, "realname " + nick);
        h.assertTrue(got(b, a.getGameProfile().getName()), "realname muet");
        // le vrai porteur de ce pseudo arrive
        ServerPlayer c = TestPlayers.join(h, nick);
        h.assertTrue(svc.holders(nick).isEmpty(), "le surnom reste au premier");
        TestPlayers.leave(a);
        TestPlayers.leave(b);
        TestPlayers.leave(c);
        h.succeed();
    }

    @GameTest(template = T, batch = "a2Fige")
    public static void figeNeJetteRien(GameTestHelper h) {
        ServerPlayer p = TestPlayers.join(h, name("Fi"));
        p.getInventory().add(new ItemStack(Items.DIAMOND, 5));
        SanctionService.get(p.server).freeze(p.getUUID(), TeleportTarget.of(p));
        p.getInventory().selected = 0;
        p.drop(true);
        int left = p.getInventory().countItem(Items.DIAMOND);
        SanctionService.get(p.server).unfreeze(p.getUUID());
        TestPlayers.leave(p);
        h.assertTrue(left == 5, "diamants restants : " + left);
        h.succeed();
    }

    @GameTest(template = T, batch = "a2Pouvoirs")
    public static void pouvoirsPerdusAvecLeRang(GameTestHelper h) {
        ServerPlayer p = TestPlayers.join(h, name("Po"));
        TestPlayers.op(p);
        cmd(p, "god");
        cmd(p, "vanish");
        FlagsData f = FlagsData.get(p.server);
        h.assertTrue(f.has(FlagsData.Flag.GOD, p.getUUID()) && f.has(FlagsData.Flag.VANISH, p.getUUID()), "pouvoirs non donnés");
        p.server.getPlayerList().getOps().remove(p.getGameProfile());
        fr.eriniumgroup.skyzer.essentials.inspect.InspectEvents.revoke(p);
        h.assertTrue(!f.has(FlagsData.Flag.GOD, p.getUUID()) && !f.has(FlagsData.Flag.VANISH, p.getUUID()) && !p.getAbilities().invulnerable, "pouvoirs gardés");
        TestPlayers.leave(p);
        h.succeed();
    }

    @GameTest(template = T, batch = "a2Espion")
    public static void messagesPrivesLusParLeStaff(GameTestHelper h) {
        ServerPlayer a = TestPlayers.join(h, name("Ea")), b = TestPlayers.join(h, name("Eb")), s = TestPlayers.join(h, name("Es")), other = TestPlayers.join(h, name("Eo"));
        TestPlayers.op(s);
        cmd(s, "spyprivate");
        TestPlayers.systemMessages(s);
        TestPlayers.systemMessages(other);
        cmd(a, "msg " + b.getGameProfile().getName() + " secretdessai");
        boolean read = got(s, "secretdessai"), leaked = got(other, "secretdessai");
        cmd(s, "spyprivate");
        cmd(a, "msg " + b.getGameProfile().getName() + " apresdessai");
        boolean after = got(s, "apresdessai");
        for (ServerPlayer p : new ServerPlayer[]{a, b, s, other}) {
            TestPlayers.leave(p);
        }
        h.assertTrue(read && !leaked && !after, "lu " + read + ", vu par un autre " + leaked + ", lu une fois coupé " + after);
        h.succeed();
    }

    @GameTest(template = T, batch = "a2Signaler")
    public static void signalementGardePuisTraite(GameTestHelper h) {
        ServerPlayer p = TestPlayers.join(h, name("Si"));
        ReportService svc = ReportService.get(p.server);
        cmd(p, "report quelqu'un vole à la forge");
        cmd(p, "report encore");
        h.assertTrue(svc.openBy(p.getUUID()) == 1, "ouverts : " + svc.openBy(p.getUUID()));
        int number = svc.open().stream().filter(r -> r.author().equals(p.getUUID())).findFirst().orElseThrow().number();
        console(p, "reports close " + number);
        h.assertTrue(svc.openBy(p.getUUID()) == 0, "toujours ouvert");
        TestPlayers.leave(p);
        h.succeed();
    }

    @GameTest(template = T, batch = "a2Muet")
    public static void dureeIllisibleRefusee(GameTestHelper h) {
        ServerPlayer p = TestPlayers.join(h, name("Mu"));
        String n = p.getGameProfile().getName();
        SanctionService svc = SanctionService.get(p.server);
        console(p, "mute " + n + " 10minutes spam");
        h.assertTrue(svc.activeMute(p.getUUID(), System.currentTimeMillis()).isEmpty(), "muet pour toujours par erreur");
        console(p, "mute " + n + " 10min spam");
        long left = svc.activeMute(p.getUUID(), System.currentTimeMillis()).orElseThrow().expiresAt() - System.currentTimeMillis();
        console(p, "unmute " + n);
        TestPlayers.leave(p);
        h.assertTrue(left > 590_000 && left <= 600_000, "durée " + left);
        h.succeed();
    }

    @GameTest(template = T, batch = "a2Absent")
    public static void sacDUnAbsent(GameTestHelper h) {
        ServerPlayer p = TestPlayers.join(h, name("Ab"));
        UUID id = p.getUUID();
        p.getInventory().setItem(3, new ItemStack(Items.DIAMOND, 7));
        p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
        p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
        p.getEnderChestInventory().setItem(5, new ItemStack(Items.EMERALD, 2));
        TestPlayers.leave(p);
        OfflineBag bag = OfflineBag.read(h.getLevel().getServer(), id).orElseThrow();
        h.assertTrue(bag.inventory().getItem(3).getCount() == 7 && bag.inventory().getItem(39).is(Items.IRON_HELMET)
                && bag.inventory().getItem(40).is(Items.SHIELD) && bag.ender().getItem(5).is(Items.EMERALD), "sac mal lu");
        h.succeed();
    }

    @GameTest(template = T, batch = "a2Vu")
    public static void invisibleParaitAbsent(GameTestHelper h) {
        ServerPlayer s = TestPlayers.join(h, name("Vs")), p = TestPlayers.join(h, name("Vp"));
        TestPlayers.op(s);
        cmd(s, "vanish");
        TestPlayers.systemMessages(p);
        cmd(p, "seen " + s.getGameProfile().getName());
        String said = String.join(" / ", TestPlayers.systemMessages(p).stream().map(Component::getString).toList());
        cmd(s, "vanish");
        cmd(p, "seen " + s.getGameProfile().getName());
        String then = String.join(" / ", TestPlayers.systemMessages(p).stream().map(Component::getString).toList());
        TestPlayers.leave(s);
        TestPlayers.leave(p);
        h.assertTrue(!said.isEmpty() && !said.equals(then), "caché : " + said + " ; visible : " + then);
        h.succeed();
    }

    @GameTest(template = T, batch = "a2Warp")
    public static void warpRefaitGardeSesReglages(GameTestHelper h) {
        ServerPlayer p = TestPlayers.join(h, name("Wa"));
        TestPlayers.op(p);
        String n = "essai_a2";
        cmd(p, "setwarp " + n + " 10 false");
        console(p, "skz warp image " + n + " palais");
        console(p, "skz warp image " + n + " n'importe");
        console(p, "skz warp description " + n + " fr_fr Un beau lieu");
        cmd(p, "setwarp " + n);
        Warp w = WarpService.get().get(n).orElseThrow();
        WarpService.get().remove(n);
        TestPlayers.leave(p);
        h.assertTrue(w.image().orElse("").equals("palais") && "Un beau lieu".equals(w.description().get("fr_fr")) && w.costCents() == 1000 && !w.isPublic(), "réglages perdus : " + w);
        h.succeed();
    }

    @GameTest(template = T, batch = "a2Loin")
    public static void absentMarquePuisRevenu(GameTestHelper h) {
        ServerPlayer p = TestPlayers.join(h, name("Af"));
        AfkService.check(p, 0);
        h.assertTrue(!AfkService.isAway(p), "absent sans limite");
        cmd(p, "afk");
        p.refreshTabListName();
        boolean away = AfkService.isAway(p) && !p.getTabListDisplayName().getString().equals(p.getDisplayName().getString());
        p.setYRot(p.getYRot() + 30);
        AfkService.check(p, 6000);
        boolean back = !AfkService.isAway(p);
        TestPlayers.leave(p);
        h.assertTrue(away && back, "absent " + away + ", revenu " + back);
        h.succeed();
    }

    @GameTest(template = T, batch = "a2Fiche")
    public static void comptesDeLaMemeAdresse(GameTestHelper h) {
        ServerPlayer s = TestPlayers.join(h, name("As")), p = TestPlayers.join(h, name("Ap"));
        TestPlayers.op(s);
        TestPlayers.systemMessages(s);
        cmd(s, "alts " + p.getGameProfile().getName());
        String ip = PlayerRecords.get(s.server).byId(p.getUUID()).orElseThrow().lastIp();
        boolean named = got(s, p.getGameProfile().getName());
        TestPlayers.leave(s);
        TestPlayers.leave(p);
        h.assertTrue(named, "alts muet (adresse " + ip + ")");
        h.succeed();
    }
}
