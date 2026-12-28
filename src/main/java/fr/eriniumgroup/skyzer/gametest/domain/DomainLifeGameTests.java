package fr.eriniumgroup.skyzer.gametest.domain;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.domain.Domain;
import fr.eriniumgroup.skyzer.domain.DomainAction;
import fr.eriniumgroup.skyzer.domain.DomainConfig;
import fr.eriniumgroup.skyzer.domain.DomainIndex;
import fr.eriniumgroup.skyzer.domain.DomainLoader;
import fr.eriniumgroup.skyzer.domain.DomainOwner;
import fr.eriniumgroup.skyzer.domain.DomainPlots;
import fr.eriniumgroup.skyzer.domain.DomainUpgrades;
import fr.eriniumgroup.skyzer.domain.DomainUpkeep;
import fr.eriniumgroup.skyzer.domain.DomainWatch;
import fr.eriniumgroup.skyzer.domain.Plot;
import fr.eriniumgroup.skyzer.domain.Upgrade;
import fr.eriniumgroup.skyzer.domain.UpkeepRules;
import fr.eriniumgroup.skyzer.domain.UpkeepRules.Stage;
import fr.eriniumgroup.skyzer.domain.web.DomainScreen;
import fr.eriniumgroup.skyzer.domain.web.PlotScreen;
import fr.eriniumgroup.skyzer.essentials.teleport.TeleportService;
import fr.eriniumgroup.skyzer.gametest.TestPlayers;
import fr.eriniumgroup.skyzer.protection.guard.Actor;
import fr.eriniumgroup.skyzer.protection.guard.TerrainGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraftforge.event.entity.living.MobSpawnEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

import static fr.eriniumgroup.skyzer.gametest.domain.DomainCast.c;

/** La vie d'un Domaine : entretien, améliorations, Parcelles. Critères 67, 69 et 74. */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DomainLifeGameTests {

    private static final String T = "empty3x3x3";
    private static final long RICH = 1_000_000_000L;

    private DomainLifeGameTests() {}

    private static void grow(DomainCast t, ServerPlayer a, Domain d, BlockPos at, int count) {
        for (int i = 0; i < count; i++) {
            t.ok(t.domains.buy(a, d, List.of(c(at, 2 + i, 0)), t.domains.price(d, 1)));
        }
    }

    // ---------------------------------------------------------------- entretien

    /** Critère 67 : les étapes se suivent, le noyau reste ; éteint, le serveur ne compte pas. */
    @GameTest(template = T, batch = "domain_upkeep")
    public static void entretienImpaye(GameTestHelper h) {
        try (DomainCast t = new DomainCast(h)) {
            ServerPlayer a = t.join("Ka", RICH), s = t.join("Kb", 0);
            BlockPos at = t.land();
            Domain d = t.domain(a, at, false);
            grow(t, a, d, at, 3);
            t.check(t.domains.weekly(d) == 3 * DomainConfig.upkeepCents(), "le noyau est gratuit : " + t.domains.weekly(d));
            t.purse(a, 0);

            long clock = t.domains.clock();
            t.domains.reloadForTest(); // un serveur éteint : le temps réel passe, pas cette horloge
            t.check(t.domains.clock() == clock, "l'arrêt a compté");
            d = t.domains.atBeacon(t.level, at).orElseThrow();

            t.days(6);
            t.check(d.stage() == Stage.PAID && t.mails(a, "upkeep_late").isEmpty(), "sixième jour : " + d.stage());
            t.days(1);
            t.check(d.stage() == Stage.WARNED && t.mails(a, "upkeep_late").size() == 1, "échéance : " + d.stage());
            t.days(6);
            t.check(d.stage() == Stage.WARNED && d.size() == 12, "première semaine de retard : " + d.stage());
            t.days(1);
            t.check(d.stage() == Stage.SUSPENDED && t.mails(a, "upkeep_suspended").size() == 1, "deuxième semaine : " + d.stage());
            t.no(t.domains.buy(a, d, List.of(c(at, 0, 2)), t.domains.price(d, 1)), "upkeep_late");
            t.days(13);
            t.check(d.stage() == Stage.SUSPENDED && d.size() == 12, "vingtième jour de retard : " + d.stage() + " " + d.size());
            t.days(1);
            t.check(d.stage() == Stage.SHRINKING && d.size() == 11 && !d.chunks().contains(c(at, 4, 0)), "le chunk le plus loin part d'abord : " + d.size());
            t.days(1);
            t.check(d.size() == 10, "un chunk par jour : " + d.size());
            t.days(40);
            t.check(d.size() == 9 && t.domains.weekly(d) == 0 && d.stage() == Stage.PAID, "le noyau reste : " + d.size() + " " + d.stage());
            t.check(!t.may(s, at.offset(16, 0, 16), DomainAction.BUILD) && t.may(s, at.offset(32, 0, 0), DomainAction.BUILD), "noyau gardé, chunk rendu");
        }
        h.succeed();
    }

    /** Payer remet tout en ordre ; l'avance garde sa valeur quand la terre grandit. */
    @GameTest(template = T, batch = "domain_ahead")
    public static void payerEtAvancer(GameTestHelper h) {
        try (DomainCast t = new DomainCast(h)) {
            ServerPlayer a = t.join("La", RICH);
            BlockPos at = t.land();
            Domain d = t.domain(a, at, false);
            t.no(DomainUpkeep.payAhead(t.domains, a, d, 1, 0), "no_upkeep");
            grow(t, a, d, at, 2);
            t.purse(a, 0);
            t.days(16);
            t.check(d.stage() == Stage.SUSPENDED, "en retard : " + d.stage());
            long weekly = t.domains.weekly(d);
            t.purse(a, weekly * 2);
            t.days(1);
            t.check(d.stage() == Stage.PAID && t.balance(a) == 0, "deux semaines dues, réglées seules : " + d.stage() + " " + t.balance(a));

            t.purse(a, RICH);
            t.no(DomainUpkeep.payAhead(t.domains, a, d, 1, weekly - 1), "price_changed");
            t.no(DomainUpkeep.payAhead(t.domains, a, d, 40, weekly * 40), "too_far");
            t.ok(DomainUpkeep.payAhead(t.domains, a, d, 8, weekly * 8));
            t.check(t.balance(a) == RICH - weekly * 8, "huit semaines payées");
            long worth = t.domains.prepaid(d);
            t.ok(t.domains.buy(a, d, List.of(c(at, 4, 0), c(at, 5, 0)), t.domains.price(d, 2)));
            t.check(Math.abs(t.domains.prepaid(d) - worth) <= 2, "l'avance a changé de valeur : " + worth + " puis " + t.domains.prepaid(d));
        }
        h.succeed();
    }

    /** Libération pour inactivité : coupée d'origine ; allumée, deux avertissements d'abord. */
    @GameTest(template = T, batch = "domain_idle")
    public static void inactivite(GameTestHelper h) {
        int before = DomainConfig.INACTIVE_DAYS.get();
        try (DomainCast t = new DomainCast(h)) {
            ServerPlayer a = t.join("Ma", 0);
            BlockPos at = t.land();
            Domain d = t.domain(a, at, false);
            t.domains.pass(60_000); // vu en ligne
            TestPlayers.leave(a);
            t.days(400);
            t.check(t.domains.byId(d.id()).isPresent(), "rien ne se libère tant que le réglage vaut 0");
            DomainConfig.INACTIVE_DAYS.set(430);
            t.days(25);
            t.check(t.mails(a, "inactive").size() == 1, "premier avertissement : " + t.mails(a, "inactive").size());
            t.days(4);
            t.check(t.mails(a, "inactive").size() == 2 && t.domains.byId(d.id()).isPresent(), "second avertissement");
            t.days(2);
            t.check(t.domains.byId(d.id()).isEmpty() && t.domains.backups().containsKey(d.id()), "libéré, avec une copie");
        } finally {
            DomainConfig.INACTIVE_DAYS.set(before);
        }
        h.succeed();
    }

    // ---------------------------------------------------------------- améliorations

    private static void take(DomainCast t, ServerPlayer p, Domain d, Upgrade u) {
        for (Upgrade.Part part : DomainUpgrades.parts(u.cost(d.level(u) + 1))) {
            for (int left = part.count(); left > 0; left -= 64) {
                p.getInventory().add(new ItemStack(part.item(), Math.min(64, left)));
            }
        }
        t.ok(DomainUpgrades.buy(t.domains, p, d, u));
        p.getInventory().clearContent();
    }

    @GameTest(template = T, batch = "domain_upgrades")
    public static void ameliorations(GameTestHelper h) {
        try (DomainCast t = new DomainCast(h)) {
            ServerPlayer a = t.join("Na", RICH), s = t.join("Nb", 0);
            BlockPos at = t.land();
            Domain d = t.domain(a, at, false);
            grow(t, a, d, at, 1);
            a.getInventory().clearContent();
            long purse = t.balance(a);
            t.no(DomainUpgrades.buy(t.domains, a, d, Upgrade.ANCHOR), "missing_items");
            t.no(DomainUpgrades.buy(t.domains, s, d, Upgrade.ANCHOR), "no_right");
            t.check(t.balance(a) == purse, "un refus a coûté");

            // Ancrage : quatre chunks tenus, plus rien quand l'entretien est suspendu
            take(t, a, d, Upgrade.ANCHOR);
            t.check(t.balance(a) == purse - DomainUpgrades.cents(Upgrade.ANCHOR.cost(1)) && d.anchored().size() == 4, "ancrés : " + d.anchored().size());
            DomainLoader.tick(a.server);
            t.check(DomainLoader.count() == 4, "chunks tenus : " + DomainLoader.count());
            t.no(DomainUpgrades.toggle(t.domains, a, d, Upgrade.ANCHOR, List.of(c(at, 1, 1), c(at, -1, -1))), "too_many_loaded");

            // Voile : plus de monstre la nuit, sauf d'un générateur
            take(t, a, d, Upgrade.VEIL);
            t.check(spawn(t, at.offset(3, 0, 3), MobSpawnType.NATURAL) == Event.Result.DENY, "un monstre apparaît sous le Voile");
            t.check(spawn(t, at.offset(3, 0, 3), MobSpawnType.SPAWNER) != Event.Result.DENY, "le Voile coupe un générateur");
            t.check(spawn(t, at.offset(80, 0, 0), MobSpawnType.NATURAL) != Event.Result.DENY, "le Voile déborde");

            // Veille : registre au second niveau, une ligne par visite
            take(t, a, d, Upgrade.WATCH);
            DomainWatch.entered(s, d);
            t.check(d.visits().isEmpty(), "le registre vient au second niveau");
            take(t, a, d, Upgrade.WATCH);
            t.no(DomainUpgrades.buy(t.domains, a, d, Upgrade.WATCH), "upgrade_max");
            ServerPlayer v = t.join("Nc", 0);
            DomainWatch.entered(v, d);
            DomainWatch.entered(v, d);
            DomainWatch.entered(a, d);
            t.check(d.visits().size() == 1, "visites notées : " + d.visits().size());

            // Seuil : seul un invité arrive
            take(t, a, d, Upgrade.THRESHOLD);
            t.near(a, at.offset(2, 0, 0));
            t.level.setBlockAndUpdate(at.offset(2, -1, 0), Blocks.STONE.defaultBlockState());
            t.ok(DomainUpgrades.arrival(t.domains, a, d));
            String name = a.getGameProfile().getName();
            t.no(DomainUpgrades.visit(t.domains, s, name), "not_invited");
            t.ok(t.domains.grant(a, d, s.getUUID(), s.getGameProfile().getName(), java.util.Set.of(DomainAction.INTERACT), 0));
            t.ok(DomainUpgrades.visit(t.domains, s, name));
            TeleportService.forget(s.getUUID());

            // Avant-poste : un Domaine de plus
            int max = t.domains.maxDomains(d.owner());
            take(t, a, d, Upgrade.OUTPOST);
            t.check(t.domains.maxDomains(d.owner()) == max + 1, "avant-poste");

            t.purse(a, 0);
            t.days(15);
            t.check(d.suspended() && d.active(Upgrade.VEIL) == 0 && t.domains.loadable(d) == 0, "améliorations en pause");
            DomainLoader.tick(a.server);
            t.check(DomainLoader.count() == 0, "encore des chunks tenus");
            t.purse(a, RICH);
            t.days(1);
            t.check(d.active(Upgrade.VEIL) == 1 && t.domains.loadable(d) == 4, "réglé : tout revient");

            // absent, il apprend au retour qui est passé
            TestPlayers.leave(a);
            ServerPlayer w = t.join("Nd", 0);
            DomainWatch.entered(w, d);
            a = t.join("Na", RICH);
            t.check(TestPlayers.systemMessages(a).stream().anyMatch(x -> x.toString().contains("domain.notice.visits") && x.toString().contains("Nd")), "personne ne lui dit rien");
            t.domains.reloadForTest();
            Domain again = t.domains.atBeacon(t.level, at).orElseThrow();
            t.check(again.level(Upgrade.WATCH) == 2 && again.anchored().size() == 4 && again.visits().size() == 2, "relu du fichier");
        }
        DomainLoader.tick(h.getLevel().getServer());
        h.succeed();
    }

    private static Event.Result spawn(DomainCast t, BlockPos at, MobSpawnType how) {
        Zombie z = EntityType.ZOMBIE.create(t.level);
        z.moveTo(at.getX() + .5, at.getY(), at.getZ() + .5, 0, 0);
        MobSpawnEvent.PositionCheck e = new MobSpawnEvent.PositionCheck(z, t.level, how, null);
        MinecraftForge.EVENT_BUS.post(e);
        return e.getResult();
    }

    // ---------------------------------------------------------------- Parcelles

    /** Critère 69 : le bailleur n'ouvre ni ne casse ; à la fin, le locataire a sept jours pour vider ses coffres. */
    @GameTest(template = T, batch = "domain_lease")
    public static void louer(GameTestHelper h) {
        try (DomainCast t = new DomainCast(h)) {
            ServerPlayer a = t.join("Oa", RICH), b = t.join("Ob", RICH), s = t.join("Oc", RICH);
            BlockPos at = t.land();
            Domain d = t.domain(a, at, false);
            BlockPos lo = at.offset(4, -1, 4), hi = at.offset(9, 6, 9), chest = at.offset(6, 0, 6), outside = at.offset(12, 0, 6);
            t.no(DomainPlots.create(t.domains, a, d, at.offset(-2, 0, -2), at.offset(2, 3, 2), "Balise"), "plot_beacon");
            t.no(DomainPlots.create(t.domains, a, d, lo, at.offset(60, 6, 9), "Trop loin"), "plot_outside");
            t.no(DomainPlots.create(t.domains, b, d, lo, hi, "Pas à moi"), "no_right");
            t.ok(DomainPlots.create(t.domains, a, d, hi, lo, "Échoppe"));
            t.no(DomainPlots.create(t.domains, a, d, hi, hi.offset(3, 3, 3), "Dessus"), "plot_overlap");
            Plot plot = d.plots().values().iterator().next();
            t.ok(DomainPlots.offer(t.domains, a, d, plot, Plot.Offer.RENT, 1_000, 2, 3_000));

            // signer : sur place, au prix montré
            t.near(b, at.offset(100, 0, 0));
            t.no(DomainPlots.sign(t.domains, b, d, plot, Plot.Offer.RENT, 4_000), "sign_there");
            t.near(b, chest);
            t.no(DomainPlots.sign(t.domains, b, d, plot, Plot.Offer.RENT, 3_999), "price_changed");
            long landlord = t.balance(a);
            t.ok(DomainPlots.sign(t.domains, b, d, plot, Plot.Offer.RENT, 4_000));
            t.check(t.balance(b) == RICH - 4_000 && t.balance(a) == landlord + 1_000, "un loyer au bailleur, la caution de côté");

            // pendant le bail
            t.level.setBlockAndUpdate(chest, Blocks.CHEST.defaultBlockState());
            ((ChestBlockEntity) t.level.getBlockEntity(chest)).setItem(0, new ItemStack(Items.DIAMOND, 5));
            for (DomainAction x : DomainAction.values()) {
                t.check(!t.may(a, chest, x) && !t.may(s, chest, x) && t.may(b, chest, x), "droits dans la Parcelle : " + x);
                t.check(t.may(a, outside, x), "le bailleur perd ses droits dehors : " + x);
            }
            t.check(!t.may(b, outside, DomainAction.BUILD), "le locataire construit dehors");
            t.check(!t.opens(a, chest) && !t.opens(s, chest) && t.opens(b, chest), "ouvrir le coffre");
            t.near(a, chest.above());
            a.gameMode.destroyBlock(chest);
            t.check(t.level.getBlockState(chest).is(Blocks.CHEST), "le bailleur a cassé le coffre");
            t.ok(DomainPlots.guest(t.domains, b, d, plot, s.getGameProfile(), true));
            t.check(t.opens(s, chest), "un invité ouvre");
            t.no(DomainPlots.delete(t.domains, a, d, plot), "plot_taken");
            t.no(t.domains.whyNotRemove(a, d), "plots_held");

            // le loyer tombe chaque semaine, puis le bail finit
            t.days(7);
            t.check(t.balance(b) == RICH - 5_000 && t.balance(a) == landlord + 2_000, "second loyer : " + (RICH - t.balance(b)));
            t.domains.reloadForTest();
            d = t.domains.atBeacon(t.level, at).orElseThrow();
            plot = d.plots().values().iterator().next();
            t.days(7);
            t.check(plot.phase() == Plot.Phase.GRACE && t.mails(b, "lease_over").size() == 1, "fin du bail : " + plot.phase());
            t.check(!t.may(b, chest.above(), DomainAction.BUILD) && t.opens(b, chest) && !t.opens(a, chest) && !t.opens(s, chest), "restitution");
            t.days(6);
            t.check(t.opens(b, chest) && !t.opens(a, chest), "sixième jour de restitution");
            t.days(1);
            t.check(plot.phase() == Plot.Phase.FREE && t.opens(a, chest) && !t.opens(b, chest), "rendue au bailleur");
            t.check(t.mails(b, "deposit_back").stream().mapToLong(m -> m.cents()).sum() == 3_000, "caution rendue");
        }
        h.succeed();
    }

    /** Loyer impayé : trois jours, puis la caution couvre et le bail s'arrête. Vente, revente sans taxe. */
    @GameTest(template = T, batch = "domain_sale")
    public static void impayesEtVente(GameTestHelper h) {
        try (DomainCast t = new DomainCast(h)) {
            ServerPlayer a = t.join("Pa", 0), b = t.join("Pb", 4_000), s = t.join("Pc", 20_000);
            BlockPos at = t.land();
            Domain d = t.domain(a, at, false);
            t.ok(DomainPlots.create(t.domains, a, d, at.offset(4, -1, 4), at.offset(9, 6, 9), "Est"));
            Plot plot = d.plots().values().iterator().next();
            t.ok(DomainPlots.offer(t.domains, a, d, plot, Plot.Offer.RENT, 1_000, 8, 3_000));
            t.near(b, at.offset(5, 0, 5));
            t.ok(DomainPlots.sign(t.domains, b, d, plot, Plot.Offer.RENT, 4_000));
            t.days(7);
            t.check(t.mails(b, "rent_late").size() == 1 && plot.phase() == Plot.Phase.LEASED, "prévenu, pas chassé");
            t.days(3);
            t.check(plot.phase() == Plot.Phase.GRACE && t.balance(a) == 2_000, "la caution paie la semaine : " + t.balance(a));
            t.days(7);
            t.check(t.mails(b, "deposit_back").get(0).cents() == 2_000 && !plot.held(), "le reste de la caution revient");

            t.ok(DomainPlots.offer(t.domains, a, d, plot, Plot.Offer.SALE, 5_000, 1, 0));
            t.near(s, at.offset(5, 0, 5));
            t.ok(DomainPlots.sign(t.domains, s, d, plot, Plot.Offer.SALE, 5_000));
            t.check(t.balance(a) == 7_000 && plot.phase() == Plot.Phase.SOLD, "vendue sans taxe");
            t.days(60);
            t.check(plot.phase() == Plot.Phase.SOLD && !t.may(a, at.offset(5, 0, 5), DomainAction.BUILD), "une vente ne finit pas");
            t.purse(b, 9_000);
            t.no(DomainPlots.offer(t.domains, a, d, plot, Plot.Offer.SALE, 1, 1, 0), "plot_taken");
            t.ok(DomainPlots.offer(t.domains, s, d, plot, Plot.Offer.SALE, 9_000, 1, 0));
            t.ok(DomainPlots.sign(t.domains, b, d, plot, Plot.Offer.SALE, 9_000));
            t.check(t.balance(s) == 24_000 && t.balance(b) == 0 && t.balance(a) == 7_000, "la revente va au vendeur seul");
            PlotScreen.open(b);
            t.check(PlotScreen.state(b, null).toString().contains("\"Est\""), "l'écran de l'occupant montre sa Parcelle");
            DomainScreen.open(a, d);
            t.check(DomainScreen.state(a, null).toString().contains("\"Est\""), "l'écran montre la Parcelle");
        }
        h.succeed();
    }

    /** Le Domaine s'en va : quatorze jours pour l'occupant, sa caution, et rien ne revient en double. */
    @GameTest(template = T, batch = "domain_evict")
    public static void finAvecLocataire(GameTestHelper h) {
        try (DomainCast t = new DomainCast(h)) {
            ServerPlayer a = t.join("Qa", RICH), b = t.join("Qb", 4_000), s = t.join("Qc", 0);
            BlockPos at = t.land();
            Domain d = t.domain(a, at, false);
            grow(t, a, d, at, 2);
            t.ok(DomainPlots.create(t.domains, a, d, at.offset(4, -1, 4), at.offset(7, 6, 7), "Coin"));
            Plot plot = d.plots().values().iterator().next();
            t.ok(DomainPlots.offer(t.domains, a, d, plot, Plot.Offer.RENT, 1_000, 8, 3_000));
            BlockPos in = at.offset(5, 0, 5);
            t.near(b, in);
            t.ok(DomainPlots.sign(t.domains, b, d, plot, Plot.Offer.RENT, 4_000));

            t.check(t.domains.staffRelease(d, "essai").key().equals("staff_closing") && t.mails(b, "plot_evicted").size() == 1, "l'occupant est prévenu");
            t.check(d.size() == 9 && !t.may(s, in, DomainAction.BUILD) && t.may(b, in, DomainAction.CONTAINER), "sa Parcelle tient encore");
            t.days(13);
            t.check(t.domains.byId(d.id()).isPresent(), "treizième jour");
            t.days(1);
            t.check(t.domains.byId(d.id()).isEmpty() && t.may(s, in, DomainAction.BUILD), "quatorzième jour");
            long back = t.mails(b, "deposit_back").stream().mapToLong(m -> m.cents()).sum();
            t.check(back > 0 && back <= 3_000, "caution : " + back);
            t.ok(t.domains.staffRestore(d.id()));
            Domain again = t.domains.byId(d.id()).orElseThrow();
            t.check(again.size() == 11, "rétabli : " + again.size());
            t.ok(t.domains.staffRelease(again, "essai"));
            t.ok(t.domains.staffRelease(again, "essai"));
            t.check(t.mails(b, "deposit_back").stream().mapToLong(m -> m.cents()).sum() == back, "caution rendue deux fois");
        }
        h.succeed();
    }

    // ---------------------------------------------------------------- charge

    /** Critère 74 : 5 000 chunks liés, mesuré. Les seuils sont larges : ils n'attrapent qu'une régression franche. */
    @GameTest(template = T, batch = "domain_load", timeoutTicks = 2400)
    public static void cinqMilleChunks(GameTestHelper h) {
        try (DomainCast t = new DomainCast(h)) {
            ServerPlayer a = t.join("Ra", 0);
            int base = 9000 * 16 + 8, side = 24;
            long t0 = System.nanoTime();
            int made = 0;
            for (int i = 0; i < 556; i++) {
                BlockPos at = new BlockPos(base + i % side * 5 * 16, 100, base - (4 + i / side) * 5 * 16);
                if (t.domains.staffGive(DomainOwner.player(new UUID(7, i)), t.level, at).ok()) {
                    made++;
                }
            }
            long create = System.nanoTime() - t0;
            int chunks = t.domains.all().stream().mapToInt(Domain::size).sum();
            Actor who = Actor.of(a);
            int allowed = 0, n = 1_000_000;
            BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
            t0 = System.nanoTime();
            for (int i = 0; i < n; i++) {
                p.set(base + i * 7919L % (side * 80), 70, base - 320 - i * 104729L % (23 * 80));
                if (TerrainGuard.allows(t.level, p, who, DomainAction.BUILD)) {
                    allowed++;
                }
            }
            long guard = System.nanoTime() - t0;
            Domain one = t.domains.all().iterator().next();
            t0 = System.nanoTime();
            t.ok(t.domains.staffTransfer(one, DomainOwner.player(new UUID(8, 0))));
            long change = System.nanoTime() - t0;
            t0 = System.nanoTime();
            t.domains.pass(60_000);
            long minute = System.nanoTime() - t0;
            t0 = System.nanoTime();
            t.domains.reloadForTest();
            long reload = System.nanoTime() - t0;
            SkyzerBeyond.LOGGER.info("[Domaines] charge : {} chunks, création {} ms, garde {} ns par question ({} permises sur {}), un changement {} ms, passage d'une minute {} ms, relecture {} ms",
                    chunks, create / 1_000_000, guard / n, allowed, n, change / 1e6, minute / 1e6, reload / 1_000_000);
            t.check(made == 556 && chunks >= 5_000, "chunks liés : " + chunks + " en " + made + " Domaines");
            t.check(allowed > n / 5 && allowed < n * 4 / 5, "la mesure doit tomber dedans et dehors : " + allowed);
            t.check(guard / n < 5_000 && minute < 50_000_000L, "trop lent");
            t.check(DomainIndex.at(t.level.dimension(), new BlockPos(base, 64, base - 320)) != null, "index");
        } finally {
            fr.eriniumgroup.skyzer.domain.DomainService.get(h.getLevel().getServer()).clearForTest();
        }
        h.succeed();
    }
}
