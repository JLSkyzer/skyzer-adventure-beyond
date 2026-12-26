package fr.eriniumgroup.skyzer.gametest.domain;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.crew.Crest;
import fr.eriniumgroup.skyzer.crew.Crew;
import fr.eriniumgroup.skyzer.crew.CrewRank;
import fr.eriniumgroup.skyzer.crew.CrewResult;
import fr.eriniumgroup.skyzer.crew.CrewRight;
import fr.eriniumgroup.skyzer.crew.CrewService;
import fr.eriniumgroup.skyzer.domain.AccessLevel;
import fr.eriniumgroup.skyzer.domain.Domain;
import fr.eriniumgroup.skyzer.domain.DomainAccess;
import fr.eriniumgroup.skyzer.domain.DomainAction;
import fr.eriniumgroup.skyzer.domain.DomainConfig;
import fr.eriniumgroup.skyzer.domain.DomainContent;
import fr.eriniumgroup.skyzer.domain.DomainExit;
import fr.eriniumgroup.skyzer.domain.DomainIndex;
import fr.eriniumgroup.skyzer.domain.DomainOwner;
import fr.eriniumgroup.skyzer.domain.DomainPlaces;
import fr.eriniumgroup.skyzer.domain.DomainResult;
import fr.eriniumgroup.skyzer.domain.DomainService;
import fr.eriniumgroup.skyzer.domain.Relation;
import fr.eriniumgroup.skyzer.domain.web.DomainScreen;
import fr.eriniumgroup.skyzer.economy.EconomyService;
import fr.eriniumgroup.skyzer.economy.TxType;
import fr.eriniumgroup.skyzer.essentials.teleport.TeleportService;
import fr.eriniumgroup.skyzer.gametest.RuinGameTests;
import fr.eriniumgroup.skyzer.gametest.TestPlayers;
import fr.eriniumgroup.skyzer.protection.guard.Actor;
import fr.eriniumgroup.skyzer.protection.guard.DomainBypass;
import fr.eriniumgroup.skyzer.protection.guard.TerrainGuard;
import fr.eriniumgroup.skyzer.protection.zone.Zone;
import fr.eriniumgroup.skyzer.protection.zone.ZoneFlag;
import fr.eriniumgroup.skyzer.protection.zone.ZoneService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/** Domaines, critères 60, 64, 65, 68 et 71. */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DomainGameTests {

    private static final String T = "empty3x3x3";
    private static final AtomicInteger NEXT = new AtomicInteger();

    private DomainGameTests() {}

    /** Joueurs et terres d'un essai ; tout disparaît à la fin. */
    private static final class Cast implements AutoCloseable {
        final GameTestHelper h;
        final ServerLevel level;
        final DomainService domains;
        final CrewService crews;
        final List<ServerPlayer> players = new ArrayList<>();
        final String suffix = Long.toString(System.nanoTime() % 1_000_000, 36);

        Cast(GameTestHelper h) {
            this.h = h;
            this.level = h.getLevel();
            this.domains = DomainService.get(level.getServer());
            this.crews = CrewService.get(level.getServer());
        }

        ServerPlayer join(String name, long cents) {
            ServerPlayer p = TestPlayers.join(h, name + suffix);
            p.setGameMode(GameType.SURVIVAL);
            EconomyService e = EconomyService.get(p.server);
            e.debit(p.getUUID(), e.balance(p.getUUID()), TxType.ADMIN, "essai");
            e.credit(p.getUUID(), cents, TxType.ADMIN, "essai");
            players.add(p);
            return p;
        }

        /** Un sol de pierre loin des autres essais. */
        BlockPos land() {
            int n = NEXT.getAndIncrement();
            BlockPos at = new BlockPos((9000 + n % 16 * 24) * 16 + 8, 100, (9000 + n / 16 * 24) * 16 + 8);
            level.setBlockAndUpdate(at.below(), Blocks.STONE.defaultBlockState());
            return at;
        }

        /** Pose vraie : la Balise en main, un clic sur le sol. */
        boolean place(ServerPlayer p, BlockPos at, boolean crew) {
            ItemStack beacon = new ItemStack(DomainContent.BEACON_ITEM.get());
            if (crew) {
                beacon.getOrCreateTag().putBoolean("Crew", true);
            }
            p.absMoveTo(at.getX() + 2.5, at.getY(), at.getZ() + .5);
            p.setItemInHand(InteractionHand.MAIN_HAND, beacon);
            BlockPos ground = at.below();
            p.gameMode.useItemOn(p, level, beacon, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(ground).add(0, .5, 0), Direction.UP, ground, false));
            return level.getBlockState(at).is(DomainContent.BEACON.get());
        }

        Domain domain(ServerPlayer p, BlockPos at, boolean crew) {
            check(place(p, at, crew), "la Balise n'a pas été posée");
            return domains.atBeacon(level, at).orElseThrow(() -> new GameTestAssertException("Balise posée sans Domaine"));
        }

        boolean may(ServerPlayer p, BlockPos at, DomainAction a) {
            return TerrainGuard.allows(level, at, Actor.of(p), a);
        }

        Crew crew(ServerPlayer captain, ServerPlayer... others) {
            ok(crews.found(captain, "Dom " + suffix, "D" + suffix.substring(0, 2), Crest.DEFAULT));
            Crew c = crews.of(captain.getUUID()).orElseThrow();
            for (ServerPlayer p : others) {
                ok(crews.invite(captain, p.getUUID(), p.getGameProfile().getName()));
                ok(crews.join(p, c.id()));
            }
            return c;
        }

        long balance(ServerPlayer p) {
            return EconomyService.get(p.server).balance(p.getUUID());
        }

        void ok(CrewResult r) {
            check(r.ok(), "refus inattendu : " + r.key());
        }

        void ok(DomainResult r) {
            check(r.ok(), "refus inattendu : " + r.key());
        }

        void no(DomainResult r, String key) {
            check(r != null && !r.ok() && r.key().equals(key), "attendu " + key + ", reçu " + (r == null ? "accord" : r.key()));
        }

        void check(boolean condition, String message) {
            if (!condition) {
                throw new GameTestAssertException(message);
            }
        }

        @Override
        public void close() {
            for (Domain d : List.copyOf(domains.all())) {
                boolean mine = players.stream().anyMatch(p -> DomainAccess.relation(d, p.getUUID()) != Relation.STRANGER);
                if (mine) {
                    domains.staffRelease(d, "essai");
                }
            }
            for (Crew c : List.copyOf(crews.all())) {
                if (players.stream().anyMatch(p -> c.member(p.getUUID()).isPresent())) {
                    crews.staffDissolve(c);
                }
            }
            players.forEach(TestPlayers::leave);
        }
    }

    private static long c(BlockPos p, int dx, int dz) {
        return ChunkPos.asLong((p.getX() >> 4) + dx, (p.getZ() >> 4) + dz);
    }

    /** Critère 64 : 3 × 3 chunks tout de suite, toute la hauteur, et encore après relecture du fichier. */
    @GameTest(template = T, batch = "domain_beacon")
    public static void poserLieNeufChunks(GameTestHelper h) {
        try (Cast t = new Cast(h)) {
            ServerPlayer a = t.join("Da", 0), b = t.join("Db", 0);
            BlockPos at = t.land();
            Domain d = t.domain(a, at, false);
            t.check(d.size() == 9 && a.getMainHandItem().isEmpty(), "neuf chunks, une Balise dépensée");
            for (int round = 0; round < 2; round++) {
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        BlockPos p = at.offset(dx * 16, dx * 60, dz * 16);
                        t.check(!t.may(b, p, DomainAction.BUILD) && t.may(a, p, DomainAction.BUILD), "chunk " + dx + "," + dz + ", tour " + round);
                    }
                }
                t.check(t.may(b, at.offset(40, 0, 0), DomainAction.BUILD), "dehors, la terre est libre");
                t.domains.reloadForTest();
            }
            Domain again = t.domains.atBeacon(t.level, at).orElseThrow();
            t.check(again.id().equals(d.id()) && again.owner().equals(d.owner()), "le Domaine relu n'est plus le même");
            t.no(t.domains.whyNotRemove(b, again), "no_right");
            t.ok(t.domains.remove(a, again));
            t.check(t.may(b, at, DomainAction.BUILD), "terre rendue");
        }
        h.succeed();
    }

    /** Critère 65 : cinq chunks, de l'argent pour quatre ; puis libération et moitié rendue. */
    @GameTest(template = T, batch = "domain_buy")
    public static void acheterToutOuRien(GameTestHelper h) {
        try (Cast t = new Cast(h)) {
            ServerPlayer a = t.join("Ea", 0);
            BlockPos at = t.land();
            Domain d = t.domain(a, at, false);
            long four = t.domains.price(d, 4), five = t.domains.price(d, 5);
            EconomyService.get(a.server).credit(a.getUUID(), four, TxType.ADMIN, "essai");
            List<Long> land = List.of(c(at, 2, 0), c(at, 3, 0), c(at, 4, 0), c(at, 5, 0), c(at, 6, 0));
            t.no(t.domains.buy(a, d, land, five), "too_poor");
            t.check(d.size() == 9 && t.balance(a) == four, "un achat refusé a laissé une trace");
            t.no(t.domains.buy(a, d, land.subList(0, 4), four - 1), "price_changed");
            t.no(t.domains.buy(a, d, List.of(c(at, 3, 0)), t.domains.price(d, 1)), "not_touching");
            t.no(t.domains.buy(a, d, List.of(c(at, 2, 2)), t.domains.price(d, 1)), "not_touching");
            t.ok(t.domains.buy(a, d, land.subList(0, 4), four));
            t.check(d.size() == 13 && t.balance(a) == 0, "achat de quatre chunks");
            t.no(t.domains.whyNotRemove(a, d), "release_first");
            t.no(t.domains.release(a, d, List.of(c(at, 3, 0))), "would_split");
            t.no(t.domains.release(a, d, List.of(c(at, 1, 0))), "bad_selection"); // le noyau ne se libère pas
            t.ok(t.domains.release(a, d, land.subList(0, 4)));
            t.check(d.size() == 9, "chunks libérés");
            long back = t.balance(a);
            t.check(back > 0 && back <= Math.round(four * DomainConfig.refundShare()), "remboursement " + back + " pour " + four);
        }
        h.succeed();
    }

    /** Critère 68 : chaque raison de refuser une pose. */
    @GameTest(template = T, batch = "domain_places")
    public static void refuserAvecLaBonneRaison(GameTestHelper h) {
        try (Cast t = new Cast(h)) {
            ServerPlayer a = t.join("Fa", 0), b = t.join("Fb", 0);
            DomainOwner other = DomainOwner.player(b.getUUID());
            BlockPos at = t.land();
            t.domain(a, at, false);
            t.no(DomainPlaces.whyNot(t.level, c(at, 1, 1), other, null), "place_taken");
            t.no(DomainPlaces.whyNot(t.level, c(at, 3, 0), other, null), "place_near");
            t.check(DomainPlaces.whyNot(t.level, c(at, 4, 0), other, null) == null, "assez loin");
            t.check(!t.place(b, at.offset(64, 0, 0), false) && b.getMainHandItem().getCount() == 1, "posée trop près, ou Balise perdue");
            t.no(t.domains.whyNotCreate(DomainOwner.player(a.getUUID()), t.level, at.offset(160, 0, 0)), "too_many");

            BlockPos spawn = t.land();
            Zone zone = new Zone("essai_domaine", t.level.dimension(), BoundingBox.fromCorners(spawn.offset(20, 0, 0), spawn.offset(21, 5, 1)), EnumSet.of(ZoneFlag.NO_CLAIM));
            ZoneService.get(a.server).put(zone);
            try {
                t.no(t.domains.whyNotCreate(other, t.level, spawn), "place_zone");
                t.check(!t.place(b, spawn, false), "Balise posée au contact du spawn");
            } finally {
                ZoneService.get(a.server).remove(zone.id());
            }

            BlockPos ruin = t.land();
            var key = RuinGameTests.install(t.level, ruin.offset(16, 0, 0));
            t.no(t.domains.whyNotCreate(other, t.level, ruin), "place_ruin");
            RuinGameTests.remove(h, key);

            ServerLevel city = a.server.getLevel(fr.eriniumgroup.skyzer.space.system.SkyzerDimensions.FROZEN_CITY);
            if (city != null) {
                long bridge = 0;
                boolean found = false;
                for (int x = 0; x < 200 && !found; x++) {
                    for (int z = 0; z < 200 && !found; z++) {
                        if (fr.eriniumgroup.skyzer.space.city.layout.CityLayout.chunkHasBridge(x, z)) {
                            bridge = ChunkPos.asLong(x, z);
                            found = true;
                        }
                    }
                }
                t.check(found, "aucun pont trouvé");
                t.no(DomainPlaces.whyNotCheap(city, bridge, other, null), "place_bridge");
            }
        }
        h.succeed();
    }

    /** Critère 60 : exclu pendant qu'il a un coffre ouvert, l'écran se ferme. Et les rangs, niveaux et verrous. */
    @GameTest(template = T, batch = "domain_rights")
    public static void rangsNiveauxEtVerrous(GameTestHelper h) {
        try (Cast t = new Cast(h)) {
            ServerPlayer a = t.join("Ga", 10_000_000), b = t.join("Gb", 0), x = t.join("Gx", 0);
            Crew crew = t.crew(a, b);
            BlockPos at = t.land();
            t.check(!t.place(b, at, true), "un nouveau ne lie pas de terre au nom de l'Équipage");
            Domain d = t.domain(a, at, true);
            t.check(d.owner().equals(DomainOwner.crew(crew.id())), "le Domaine est à l'Équipage");
            BlockPos chest = at.offset(3, 0, 0);
            t.level.setBlockAndUpdate(chest, Blocks.CHEST.defaultBlockState());
            t.check(!t.may(x, chest, DomainAction.CONTAINER), "étranger");
            t.check(t.may(b, chest, DomainAction.CONTAINER) == crew.can(b.getUUID(), CrewRight.OPEN), "le rang décide");
            t.ok(t.crews.setRank(a, b.getUUID(), CrewRank.MEMBER));
            t.check(t.may(b, chest, DomainAction.CONTAINER) && t.may(b, chest, DomainAction.BUILD), "équipier");

            t.ok(t.domains.setLock(a, d, List.of(chest), new Domain.Lock(null, "", CrewRank.SECOND.id())));
            t.check(!t.may(b, chest, DomainAction.CONTAINER) && !t.may(b, chest, DomainAction.BUILD) && t.may(a, chest, DomainAction.CONTAINER), "verrou de rang");
            t.check(t.may(b, chest.above(), DomainAction.BUILD), "le verrou ne vaut que pour son coffre");
            t.ok(t.domains.setLock(a, d, List.of(chest), null));

            t.ok(t.domains.setLevel(a, d, DomainAction.CONTAINER, AccessLevel.EVERYONE));
            t.check(t.may(x, chest, DomainAction.CONTAINER) && !t.may(x, chest, DomainAction.BUILD), "ouvert à tous");
            t.ok(t.domains.setLevel(a, d, DomainAction.CONTAINER, AccessLevel.MEMBERS));
            t.ok(t.domains.grant(a, d, x.getUUID(), "x", EnumSet.of(DomainAction.BUILD), 2));
            t.check(t.may(x, chest, DomainAction.BUILD) && !t.may(x, chest, DomainAction.CONTAINER), "invité pour construire");
            t.ok(t.domains.revoke(a, d, x.getUUID()));
            t.no(t.domains.setLevel(b, d, DomainAction.BUILD, AccessLevel.EVERYONE), "no_right");

            b.absMoveTo(chest.getX() + 1.5, chest.getY(), chest.getZ() + .5);
            b.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            b.gameMode.useItemOn(b, t.level, ItemStack.EMPTY, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(chest), Direction.UP, chest, false));
            t.check(b.containerMenu != b.inventoryMenu, "le membre ouvre le coffre");
            t.ok(t.crews.kick(a, b.getUUID()));
            t.check(b.containerMenu == b.inventoryMenu, "exclu, il garde le coffre ouvert");
            t.check(!t.may(b, chest, DomainAction.CONTAINER), "exclu, il ouvre encore");
        }
        h.succeed();
    }

    /** Apporter son Domaine est un choix ; dissous, l'Équipage le rend à son Capitaine. */
    @GameTest(template = T, batch = "domain_crew")
    public static void apporterPuisDissoudre(GameTestHelper h) {
        try (Cast t = new Cast(h)) {
            ServerPlayer a = t.join("Ha", 10_000_000), b = t.join("Hb", 0);
            BlockPos at = t.land();
            Domain d = t.domain(a, at, false);
            Crew crew = t.crew(a, b);
            t.check(d.owner().equals(DomainOwner.player(a.getUUID())), "fonder n'apporte rien");
            t.ok(t.domains.bringToCrew(a, d));
            t.check(d.owner().equals(DomainOwner.crew(crew.id())) && d.ownerName().equals(crew.name()), "apporté");
            t.crews.staffDissolve(crew);
            t.check(d.owner().equals(DomainOwner.player(a.getUUID())), "rendu au Capitaine");
            t.check(!t.may(b, at, DomainAction.BUILD), "l'ancien membre n'y peut plus rien");
        }
        h.succeed();
    }

    /** E5.5 : un membre exclu retrouve son bloc protégé, contenu compris, dans son courrier. */
    @GameTest(template = T, batch = "domain_returns", timeoutTicks = 200)
    public static void blocsRendusAuMembreExclu(GameTestHelper h) {
        Cast t = new Cast(h);
        ServerPlayer a = t.join("Ka", 1_000_000), b = t.join("Kb", 0);
        Crew crew = t.crew(a, b);
        BlockPos at = t.land();
        t.domain(a, at, true);
        t.level.setBlockAndUpdate(at.offset(3, 0, 0), fr.eriniumgroup.skyzer.messenger.auto.AutoContent.SHIPPING_TERMINAL.get().defaultBlockState());
        var terminal = (fr.eriniumgroup.skyzer.messenger.terminal.AbstractTerminalBlockEntity) t.level.getBlockEntity(at.offset(3, 0, 0));
        terminal.setOwner(b);
        terminal.buffer().setStackInSlot(0, new ItemStack(net.minecraft.world.item.Items.DIAMOND, 5));
        t.ok(t.crews.kick(a, b.getUUID()));
        h.runAfterDelay(30, () -> {
            try (t) {
                t.check(t.level.isEmptyBlock(at.offset(3, 0, 0)), "le terminal est encore là");
                t.check(t.level.getBlockState(at).is(DomainContent.BEACON.get()), "la Balise a été emportée");
                var items = fr.eriniumgroup.skyzer.mail.MailService.get(b.server).inbox(b.getUUID()).stream().flatMap(m -> m.items().stream()).toList();
                t.check(items.stream().anyMatch(i -> i.is(net.minecraft.world.item.Items.DIAMOND) && i.getCount() == 5) && items.size() == 2, "courrier : " + items);
            }
            h.succeed();
        });
    }

    /** Critère 71 : le staff est bloqué comme un joueur tant qu'il n'a pas demandé le passe-droit. */
    @GameTest(template = T, batch = "domain_staff")
    public static void staffSansPasseDroit(GameTestHelper h) {
        try (Cast t = new Cast(h)) {
            ServerPlayer a = t.join("Ia", 0), s = t.join("Is", 0);
            TestPlayers.op(s);
            BlockPos at = t.land();
            Domain d = t.domain(a, at, false);
            t.check(!t.may(s, at, DomainAction.BUILD), "le staff casse sans l'avoir demandé");
            t.check(DomainBypass.toggle(s) && t.may(s, at, DomainAction.BUILD), "passe-droit demandé");
            DomainBypass.toggle(s);
            t.check(!t.may(s, at, DomainAction.BUILD), "passe-droit rendu");

            t.ok(t.domains.staffRelease(d, "essai"));
            t.check(DomainIndex.at(t.level.dimension(), at) == null, "libéré");
            t.ok(t.domains.staffRestore(d.id()));
            t.check(!t.may(s, at, DomainAction.BUILD) && t.may(a, at, DomainAction.BUILD), "rétabli");
            t.domains.staffLimit(DomainOwner.player(a.getUUID()), 9);
            Domain back = t.domains.atBeacon(t.level, at).orElseThrow();
            t.no(t.domains.buy(a, back, List.of(c(at, 2, 0)), t.domains.price(back, 1)), "too_big");
            t.domains.staffLimit(DomainOwner.player(a.getUUID()), -1);
            t.ok(t.domains.staffTransfer(back, DomainOwner.player(s.getUUID())));
            t.check(!t.may(a, at, DomainAction.BUILD), "transféré");
        }
        h.succeed();
    }

    /** Enfermé chez autrui, on sort toujours ; et l'écran dit à chacun ce qu'il peut faire. */
    @GameTest(template = T, batch = "domain_exit")
    public static void sortirEtEcran(GameTestHelper h) {
        try (Cast t = new Cast(h)) {
            ServerPlayer a = t.join("Ja", 1_000_000), b = t.join("Jb", 0);
            BlockPos at = t.land();
            Domain d = t.domain(a, at, false);
            b.absMoveTo(at.getX() + .5, at.getY(), at.getZ() + 2.5);
            t.ok(DomainExit.leave(b));
            TeleportService.forget(b.getUUID());
            b.absMoveTo(at.getX() + 200, at.getY(), at.getZ());
            t.no(DomainExit.leave(b), "already_out");

            DomainScreen.open(a, d);
            var state = DomainScreen.state(a, null);
            t.check(state.getAsJsonObject("domain").get("manage").getAsBoolean() && state.getAsJsonObject("map").has("blocked"), "écran du propriétaire");
            t.check(state.toString().length() < 60_000, "état trop lourd : " + state.toString().length());
            DomainScreen.open(b, null);
            t.check(!DomainScreen.state(b, null).has("domain"), "écran d'un joueur sans terre");
            DomainScreen.forget(a.getUUID());
        }
        h.succeed();
    }
}
