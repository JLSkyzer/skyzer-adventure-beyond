package fr.eriniumgroup.skyzer.gametest.domain;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.crew.Crew;
import fr.eriniumgroup.skyzer.crew.CrewChat;
import fr.eriniumgroup.skyzer.crew.CrewRank;
import fr.eriniumgroup.skyzer.crew.web.CrewScreen;
import fr.eriniumgroup.skyzer.domain.AccessLevel;
import fr.eriniumgroup.skyzer.domain.Domain;
import fr.eriniumgroup.skyzer.domain.DomainAction;
import fr.eriniumgroup.skyzer.domain.DomainContent;
import fr.eriniumgroup.skyzer.domain.DomainIndex;
import fr.eriniumgroup.skyzer.domain.DomainOwner;
import fr.eriniumgroup.skyzer.domain.DomainPlots;
import fr.eriniumgroup.skyzer.domain.DomainUpgrades;
import fr.eriniumgroup.skyzer.domain.Plot;
import fr.eriniumgroup.skyzer.domain.web.DomainScreen;
import fr.eriniumgroup.skyzer.gametest.TestPlayers;
import fr.eriniumgroup.skyzer.messenger.auto.AutoContent;
import fr.eriniumgroup.skyzer.messenger.terminal.AbstractTerminalBlockEntity;
import fr.eriniumgroup.skyzer.world.miniboss.MiniBossDirector;
import fr.eriniumgroup.skyzer.world.miniboss.MiniBossKind;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.LargeFireball;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import static fr.eriniumgroup.skyzer.gametest.domain.DomainCast.c;

/** Corrections de l'audit sur les Domaines et les Équipages. */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DomainAuditGameTests {

    private static final String T = "empty3x3x3";
    private static final long RICH = 1_000_000_000L;

    private DomainAuditGameTests() {}

    /** Pose vraie d'un bloc sur le sol, à cet endroit ; vrai s'il est resté. Pas de clic sur le voisin : un coffre verrouillé refuserait déjà le clic. */
    private static boolean puts(DomainCast t, ServerPlayer p, Item item, BlockPos spot) {
        BlockPos against = spot.below();
        Direction side = Direction.UP;
        if (t.level.isEmptyBlock(against)) {
            t.level.setBlockAndUpdate(against, Blocks.STONE.defaultBlockState());
        }
        ItemStack stack = new ItemStack(item);
        t.near(p, spot.offset(2, 0, 2));
        p.setItemInHand(InteractionHand.MAIN_HAND, stack);
        p.setShiftKeyDown(true);
        p.gameMode.useItemOn(p, t.level, stack, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(against).relative(side, .5), side, against, false));
        p.setShiftKeyDown(false);
        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        return !t.level.isEmptyBlock(spot);
    }

    @GameTest(template = T, batch = "a3_locks")
    public static void verrousDesMembres(GameTestHelper h) {
        try (DomainCast t = new DomainCast(h)) {
            ServerPlayer a = t.join("Aa", RICH), b = t.join("Ab", 0), m = t.join("Ac", 0);
            t.crew(a, b, m);
            for (ServerPlayer p : List.of(b, m)) {
                t.ok(t.crews.setRank(a, p.getUUID(), CrewRank.MEMBER));
            }
            BlockPos at = t.land(), chest = at.offset(5, 0, 0);
            Domain d = t.domain(a, at, true);
            t.level.setBlockAndUpdate(chest, Blocks.CHEST.defaultBlockState());
            Domain.Lock mine = new Domain.Lock(b.getUUID(), b.getGameProfile().getName(), null);
            t.no(t.domains.setLock(b, d, List.of(chest), new Domain.Lock(m.getUUID(), "m", null)), "lock_self");
            t.ok(t.domains.setLock(b, d, List.of(chest), mine));
            t.no(t.domains.setLock(m, d, List.of(chest), null), "lock_other");
            t.no(t.domains.setLock(m, d, List.of(chest), new Domain.Lock(m.getUUID(), "m", null)), "lock_other");
            t.check(t.opens(b, chest) && !t.opens(m, chest), "le verrou d'un membre");
            t.check(!puts(t, m, Items.HOPPER, chest.east()), "un entonnoir posé contre un coffre verrouillé");
            t.check(puts(t, m, Items.STONE, chest.east()), "un simple bloc reste permis");
            t.check(puts(t, b, Items.HOPPER, chest.west()), "chez lui, il branche ce qu'il veut");
            t.near(b, chest.above(2));
            b.gameMode.destroyBlock(chest);
            t.check(t.level.isEmptyBlock(chest) && d.locks().isEmpty(), "coffre cassé, verrou resté : " + d.locks().size());
            t.ok(t.crews.kick(a, b.getUUID()));
            t.no(t.domains.setLock(b, d, List.of(chest), mine), "no_right");
        }
        h.succeed();
    }

    @GameTest(template = T, batch = "a3_guests")
    public static void invitesEtNoms(GameTestHelper h) {
        try (DomainCast t = new DomainCast(h)) {
            ServerPlayer a = t.join("Ba", RICH), b = t.join("Bb", 0), x = t.join("Bx", 0);
            BlockPos at = t.land();
            Crew crew = t.crew(a);
            Domain d = t.domain(a, at, true);
            // une invitation d'avant ne survit ni à l'arrivée ni au départ
            t.ok(t.domains.grant(a, d, b.getUUID(), "b", EnumSet.allOf(DomainAction.class), 0));
            t.ok(t.crews.invite(a, b.getUUID(), "b"));
            t.ok(t.crews.join(b, crew.id()));
            t.ok(t.crews.kick(a, b.getUUID()));
            t.check(!t.may(b, at.above(3), DomainAction.BUILD), "exclu, encore invité");
            // des droits au détail
            t.ok(t.domains.grant(a, d, x.getUUID(), "x", Set.of(DomainAction.CONTAINER), 0));
            t.check(t.may(x, at.above(3), DomainAction.CONTAINER) && !t.may(x, at.above(3), DomainAction.BUILD), "invité aux coffres");
            t.ok(t.domains.setGrant(a, d, x.getUUID(), Set.of(DomainAction.BUILD)));
            t.check(!t.may(x, at.above(3), DomainAction.CONTAINER) && t.may(x, at.above(3), DomainAction.BUILD), "droits changés");
            t.no(t.domains.setGrant(b, d, x.getUUID(), Set.of(DomainAction.BUILD)), "no_right");
            // un nom, propre et retrouvé
            t.ok(t.domains.rename(a, d, "  Port§c   Braise " + t.suffix));
            t.check(d.name().equals("Portc Braise " + t.suffix), "nom : " + d.name());
            t.no(t.domains.rename(a, d, "Staff officiel"), "name_forbidden");
            t.no(t.domains.rename(b, d, "Pris"), "no_right");
            var names = DomainUpgrades.names(List.of(d, d));
            t.check(names.containsKey(d.name()) && names.containsKey(d.name() + " 2"), "deux Domaines du même nom : " + names.keySet());
            DomainScreen.open(a, d);
            String page = DomainScreen.state(a, null).toString();
            t.check(page.contains("\"may\":[\"build\"]") && page.contains("maxBeacons"), "écran : " + page);
            DomainScreen.forget(a.getUUID());
            t.check(crew.acts().stream().anyMatch(e -> e.kind().equals("guest")) && crew.acts().stream().anyMatch(e -> e.kind().equals("land_name")), "registre : " + crew.acts());
            t.domains.reloadForTest();
            t.check(t.domains.atBeacon(t.level, at).orElseThrow().name().startsWith("Portc"), "nom relu du fichier");
        }
        h.succeed();
    }

    @GameTest(template = T, batch = "a3_captain")
    public static void terresDeLEquipage(GameTestHelper h) {
        try (DomainCast t = new DomainCast(h)) {
            ServerPlayer a = t.join("Ca", RICH), b = t.join("Cb", RICH);
            Crew crew = t.crew(a, b);
            t.ok(t.crews.setRank(a, b.getUUID(), CrewRank.MEMBER));
            t.ok(t.crews.setRank(a, b.getUUID(), CrewRank.SECOND));
            BlockPos at = t.land();
            Domain d = t.domain(b, at, false);
            t.ok(t.domains.bringToCrew(b, d));
            t.ok(t.crews.deposit(a, 10_000_000, ""));
            t.ok(t.domains.buy(b, d, List.of(c(at, 2, 0), c(at, 3, 0)), t.domains.price(d, 2)));
            t.no(t.domains.whyNotRemove(b, d), "captain_only");
            t.ok(t.domains.release(b, d, List.of(c(at, 3, 0))));
            t.check(t.mails(a, "released").size() == 1, "le Capitaine n'est pas prévenu");
            t.ok(t.domains.release(b, d, List.of(c(at, 2, 0))));
            // la copie garde l'état d'avant le premier geste
            t.ok(t.domains.staffRestore(d.id()));
            Domain back = t.domains.atBeacon(t.level, at).orElseThrow();
            t.check(back.bought().size() == 2, "terres rétablies : " + back.bought().size());

            t.no(t.domains.giveBack(b, back, b.getUUID()), "captain_only");
            t.check(b.getUUID().equals(back.broughtBy()), "apporté par");
            t.ok(t.domains.giveBack(a, back, b.getUUID()));
            t.check(back.owner().equals(DomainOwner.player(b.getUUID())) && back.broughtBy() == null && t.mails(b, "given_back").size() == 1, "rendu");
            List<String> kinds = crew.acts().stream().map(Crew.Act::kind).toList();
            t.check(kinds.containsAll(List.of("land_bring", "land_buy", "land_release", "land_back", "rank", "join")), "registre : " + kinds);
            t.check(crew.acts().stream().noneMatch(e -> e.text().getString().isBlank()), "ligne vide");
        }
        h.succeed();
    }

    @GameTest(template = T, batch = "a3_allies")
    public static void alliesAuDetail(GameTestHelper h) {
        try (DomainCast t = new DomainCast(h)) {
            ServerPlayer a = t.join("Da", RICH), x = t.join("Dx", RICH);
            Crew crew = t.crew(a);
            t.ok(t.crews.found(x, "Voisins " + t.suffix, "V" + t.suffix.substring(0, 2), fr.eriniumgroup.skyzer.crew.Crest.DEFAULT));
            Crew other = t.crews.of(x.getUUID()).orElseThrow();
            BlockPos at = t.land(), spot = at.above(3);
            Domain d = t.domain(a, at, true);
            t.ok(t.domains.setLevel(a, d, DomainAction.CONTAINER, AccessLevel.ALLIES));
            t.ok(t.crews.ally(a, other.id()));
            t.ok(t.crews.ally(x, crew.id()));
            t.check(t.may(x, spot, DomainAction.CONTAINER), "allié");
            t.ok(t.crews.setAllyRight(a, other.id(), Set.of(DomainAction.CONTAINER), false));
            t.check(!t.may(x, spot, DomainAction.CONTAINER), "droit retiré à cet allié");
            t.ok(t.crews.setAllyRight(a, other.id(), Set.of(DomainAction.CONTAINER), true));
            t.check(t.may(x, spot, DomainAction.CONTAINER), "droit rendu");

            TestPlayers.systemMessages(x).clear();
            t.check(CrewChat.sendAllies(a, "cap au nord"), "message d'alliance");
            t.check(CrewChat.recent(x, other.id()).stream().anyMatch(l -> l.text().equals("cap au nord") && crew.tag().equals(l.from())), "reçu par l'allié");
            t.check(CrewChat.send(a, "entre nous") && CrewChat.recent(x, other.id()).stream().noneMatch(l -> l.text().equals("entre nous")), "l'allié lit l'Équipage");
            String page = CrewScreen.state(a, null).toString();
            t.check(page.contains("entre nous") && page.contains("\"acts\"") && page.contains("\"may\""), "écran : " + page);
        }
        h.succeed();
    }

    @GameTest(template = T, batch = "a3_plots", timeoutTicks = 200)
    public static void preterEtDemenager(GameTestHelper h) {
        DomainCast t = new DomainCast(h);
        ServerPlayer a = t.join("Ea", RICH), b = t.join("Eb", RICH), s = t.join("Ec", RICH);
        BlockPos at = t.land(), in = at.offset(6, 0, 6), door = at.offset(2, 0, 5);
        Domain d = t.domain(a, at, false);
        t.ok(DomainPlots.create(t.domains, a, d, at.offset(4, -1, 4), at.offset(9, 6, 9), "Prêt"));
        Plot plot = d.plots().values().iterator().next();
        t.ok(t.domains.setLevel(a, d, DomainAction.INTERACT, AccessLevel.NOBODY));
        t.check(!t.may(b, door, DomainAction.INTERACT), "porte fermée aux étrangers");
        t.no(DomainPlots.lend(t.domains, a, d, plot, a.getGameProfile()), "own_plot");
        t.no(DomainPlots.lend(t.domains, b, d, plot, b.getGameProfile()), "no_right");
        t.ok(DomainPlots.lend(t.domains, a, d, plot, b.getGameProfile()));
        t.check(plot.phase() == Plot.Phase.LENT && t.may(b, in, DomainAction.BUILD) && !t.may(a, in, DomainAction.BUILD), "prêtée");
        t.check(t.may(b, door, DomainAction.INTERACT) && !t.may(b, door, DomainAction.BUILD), "l'occupant ouvre les portes du chemin");
        t.days(60);
        t.check(plot.phase() == Plot.Phase.LENT, "un prêt ne finit pas seul : " + plot.phase());
        t.domains.reloadForTest();
        d = t.domains.atBeacon(t.level, at).orElseThrow();
        plot = d.plots().values().iterator().next();
        t.ok(DomainPlots.takeBack(t.domains, a, d, plot));
        t.check(plot.phase() == Plot.Phase.GRACE && t.mails(b, "loan_over").size() == 1, "reprise : " + plot.phase());

        // en déménagement : démonter oui, poser non
        t.level.setBlockAndUpdate(in, Blocks.STONE.defaultBlockState());
        t.check(!puts(t, b, Items.STONE, in.above()), "il construit encore");
        t.near(b, in.above(2));
        b.gameMode.destroyBlock(in);
        t.check(t.level.isEmptyBlock(in), "il ne peut pas démonter");
        t.level.setBlockAndUpdate(in, Blocks.STONE.defaultBlockState());
        t.near(s, in.above(2));
        s.gameMode.destroyBlock(in);
        t.check(t.level.getBlockState(in).is(Blocks.STONE), "un passant démonte");

        // ce qu'il laisse d'incassable lui revient, même quand le staff libère
        t.level.setBlockAndUpdate(in, AutoContent.SHIPPING_TERMINAL.get().defaultBlockState());
        var terminal = (AbstractTerminalBlockEntity) t.level.getBlockEntity(in);
        terminal.setOwner(b);
        terminal.buffer().setStackInSlot(0, new ItemStack(Items.DIAMOND, 5));
        t.ok(DomainPlots.staffFree(t.domains, d, plot));
        t.no(DomainPlots.staffFree(t.domains, d, plot), "plot_not_held");
        h.runAfterDelay(40, () -> {
            try (t) {
                t.check(t.level.isEmptyBlock(in) && t.level.getBlockState(at).is(DomainContent.BEACON.get()), "le terminal est encore là");
                t.check(fr.eriniumgroup.skyzer.mail.MailService.get(b.server).inbox(b.getUUID()).stream().flatMap(m -> m.items().stream())
                        .anyMatch(i -> i.is(Items.DIAMOND) && i.getCount() == 5), "contenu perdu");
            }
            h.succeed();
        });
    }

    @GameTest(template = T, batch = "a3_warnings")
    public static void prevenirATemps(GameTestHelper h) {
        try (DomainCast t = new DomainCast(h)) {
            ServerPlayer a = t.join("Fa", RICH), b = t.join("Fb", RICH), s = t.join("Fc", RICH);
            BlockPos at = t.land();
            Domain d = t.domain(a, at, false);
            t.ok(t.domains.buy(a, d, List.of(c(at, 2, 0)), t.domains.price(d, 1)));
            t.ok(DomainPlots.create(t.domains, a, d, at.offset(4, -1, 4), at.offset(9, 6, 9), "Bail"));
            Plot plot = d.plots().values().iterator().next();
            t.ok(DomainPlots.offer(t.domains, a, d, plot, Plot.Offer.RENT, 1_000, 1, 0));
            t.near(b, at.offset(5, 0, 5));
            t.ok(DomainPlots.sign(t.domains, b, d, plot, Plot.Offer.RENT, 1_000));
            t.days(3);
            t.check(t.mails(b, "lease_ending").isEmpty() && t.mails(b, "lease_ending_last").isEmpty(), "prévenu trop tôt");
            t.purse(a, 0);
            t.days(2);
            t.domains.pass(1000);
            t.check(t.mails(b, "lease_ending").size() + t.mails(b, "lease_ending_last").size() == 1, "fin de bail annoncée une fois");
            t.check(t.mails(a, "upkeep_soon").size() == 1, "échéance annoncée : " + t.mails(a, "upkeep_soon").size());
            // le staff confie la Parcelle à un autre
            t.ok(DomainPlots.staffTransfer(t.domains, d, plot, s.getGameProfile()));
            t.check(t.may(s, at.offset(6, 0, 6), DomainAction.BUILD) && !t.may(b, at.offset(6, 0, 6), DomainAction.BUILD)
                    && t.mails(b, "plot_staff_moved").size() == 1 && t.mails(s, "plot_staff_yours").size() == 1, "Parcelle transférée");
        }
        h.succeed();
    }

    @GameTest(template = T, batch = "a3_harm")
    public static void betesEtFoudre(GameTestHelper h) {
        try (DomainCast t = new DomainCast(h)) {
            ServerPlayer a = t.join("Ga", RICH), x = t.join("Gx", 0);
            BlockPos at = t.land();
            t.domain(a, at, false);
            LivingEntity cow = EntityType.COW.create(t.level), zombie = EntityType.ZOMBIE.create(t.level);
            for (LivingEntity e : List.of(cow, zombie)) {
                e.moveTo(at.getX() + 3.5, at.getY(), at.getZ() + 3.5);
                t.level.addFreshEntity(e);
            }
            t.near(x, at.offset(4, 0, 4));
            t.check(!cow.addEffect(new MobEffectInstance(MobEffects.POISON, 100), x), "poison d'un étranger");
            t.check(cow.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100), x), "un soin passe");
            t.check(cow.addEffect(new MobEffectInstance(MobEffects.POISON, 100), a), "chez lui, il fait ce qu'il veut");
            t.check(zombie.hurt(x.damageSources().playerAttack(x), 1), "un monstre reste attaquable");
            zombie.invulnerableTime = 0;
            zombie.setCustomName(net.minecraft.network.chat.Component.literal("Rex"));
            t.check(!zombie.hurt(x.damageSources().playerAttack(x), 1), "un monstre nommé est à quelqu'un");
            ((net.minecraft.world.entity.Mob) zombie).setTarget(x);
            t.check(zombie.hurt(x.damageSources().playerAttack(x), 1), "sauf s'il attaque");

            LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(t.level);
            bolt.moveTo(Vec3.atBottomCenterOf(at.offset(3, 0, 0)));
            bolt.setCause(x);
            t.check(!t.level.addFreshEntity(bolt), "la foudre d'un étranger tombe chez lui");

            // le tireur se déconnecte : sa boule de feu reste la sienne
            LargeFireball ball = new LargeFireball(t.level, x, 0, -1, 0, 1);
            ball.moveTo(at.getX() + 3.5, at.getY() + 5, at.getZ() + .5);
            t.level.addFreshEntity(ball);
            t.check(x.getUUID().equals(fr.eriniumgroup.skyzer.protection.guard.Actor.of(ball).id()), "tireur connu");
            ball.setOwner(null);
            t.check(x.getUUID().equals(fr.eriniumgroup.skyzer.protection.guard.Actor.of(ball).id()), "tireur oublié");
            cow.discard();
            zombie.discard();
            ball.discard();
        }
        h.succeed();
    }

    /** Un mini-boss n'apparaît ni dans un Domaine, ni dans le chunk d'à côté. */
    @GameTest(template = "empty3x3x3", batch = "dom11MiniBoss")
    public static void aucunMiniBossChezUnJoueur(GameTestHelper h) {
        try (DomainCast c = new DomainCast(h)) {
            BlockPos at = c.land();
            Domain d = c.domain(c.join("Mb", 1_000_000), at, false);
            int east = 0;
            while (DomainIndex.at(c.level.dimension(), (at.getX() >> 4) + east, at.getZ() >> 4) != null) {
                east++;
            }
            c.check(MiniBossDirector.spawn(c.level, at.above(), MiniBossKind.ROGUE_AUTOMATON) == null, "apparu dans le Domaine");
            c.check(MiniBossDirector.spawn(c.level, at.offset(east * 16, 1, 0), MiniBossKind.ROGUE_AUTOMATON) == null, "apparu contre le Domaine");
        }
        h.succeed();
    }
}
