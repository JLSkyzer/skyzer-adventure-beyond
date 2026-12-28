package fr.eriniumgroup.skyzer.gametest.crew;

import com.google.gson.JsonObject;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.chronicles.ChroniclesService;
import fr.eriniumgroup.skyzer.chronicles.ClaimResult;
import fr.eriniumgroup.skyzer.chronicles.progress.QuestStatus;
import fr.eriniumgroup.skyzer.contracts.model.Contract;
import fr.eriniumgroup.skyzer.contracts.model.ContractDraft;
import fr.eriniumgroup.skyzer.contracts.model.ContractPeriod;
import fr.eriniumgroup.skyzer.contracts.model.ContractType;
import fr.eriniumgroup.skyzer.contracts.model.Difficulty;
import fr.eriniumgroup.skyzer.contracts.model.TargetKind;
import fr.eriniumgroup.skyzer.core.progress.ReputationService;
import fr.eriniumgroup.skyzer.core.progress.SkyzerOrder;
import fr.eriniumgroup.skyzer.crew.Crest;
import fr.eriniumgroup.skyzer.crew.Crew;
import fr.eriniumgroup.skyzer.crew.CrewChat;
import fr.eriniumgroup.skyzer.crew.CrewConfig;
import fr.eriniumgroup.skyzer.crew.CrewIndex;
import fr.eriniumgroup.skyzer.crew.CrewRank;
import fr.eriniumgroup.skyzer.crew.CrewResult;
import fr.eriniumgroup.skyzer.crew.CrewRight;
import fr.eriniumgroup.skyzer.crew.CrewService;
import fr.eriniumgroup.skyzer.crew.contract.CrewContracts;
import fr.eriniumgroup.skyzer.crew.web.CrewScreen;
import fr.eriniumgroup.skyzer.economy.EconomyService;
import fr.eriniumgroup.skyzer.economy.TxType;
import fr.eriniumgroup.skyzer.essentials.chat.IgnoreService;
import fr.eriniumgroup.skyzer.gametest.ChronicleTestData;
import fr.eriniumgroup.skyzer.gametest.Reflect;
import fr.eriniumgroup.skyzer.gametest.TaczGuns;
import fr.eriniumgroup.skyzer.gametest.TestPlayers;
import fr.eriniumgroup.skyzer.mail.MailService;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Équipages, critères 59 à 63 (celui des balles TaCZ ne se joue que dans le pack). */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CrewGameTests {

    private static final String T = "empty3x3x3";
    private static final String COMMAND = "{'type':'command'}";
    private static final String COINS = "'rewards':[{'type':'eclats','cents':500}],";

    private CrewGameTests() {}

    /** Joueurs d'un essai, avec de quoi fonder ; tout Équipage créé disparaît avec eux. */
    private static final class Cast implements AutoCloseable {
        final GameTestHelper h;
        final CrewService crews;
        final List<ServerPlayer> players = new ArrayList<>();
        final String suffix = Long.toString(System.nanoTime() % 1_000_000, 36);

        Cast(GameTestHelper h) {
            this.h = h;
            this.crews = CrewService.get(h.getLevel().getServer());
        }

        ServerPlayer join(String name) {
            ServerPlayer p = TestPlayers.join(h, name + suffix);
            p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            EconomyService.get(p.server).credit(p.getUUID(), 1_000_000, TxType.ADMIN, "essai");
            players.add(p);
            return p;
        }

        Crew found(ServerPlayer p, String name) {
            ok(crews.found(p, name + " " + suffix, tag(name), Crest.DEFAULT));
            return crews.of(p.getUUID()).orElseThrow();
        }

        String tag(String name) {
            return name.substring(0, 2) + suffix.substring(Math.max(0, suffix.length() - 3));
        }

        void enter(ServerPlayer captain, ServerPlayer p) {
            ok(crews.invite(captain, p.getUUID(), p.getGameProfile().getName()));
            ok(crews.join(p, crews.of(captain.getUUID()).orElseThrow().id()));
        }

        void ok(CrewResult r) {
            check(r.ok(), "refus inattendu : " + r.key());
        }

        void no(CrewResult r, String key) {
            check(!r.ok() && r.key().equals(key), "attendu " + key + ", reçu " + r.key());
        }

        void check(boolean condition, String message) {
            if (!condition) {
                throw new net.minecraft.gametest.framework.GameTestAssertException(message);
            }
        }

        long balance(UUID id) {
            return EconomyService.get(h.getLevel().getServer()).balance(id);
        }

        @Override
        public void close() {
            CrewService.setClockForTest(null);
            for (Crew c : List.copyOf(crews.all())) {
                if (players.stream().anyMatch(p -> c.member(p.getUUID()).isPresent())) {
                    crews.staffDissolve(c);
                }
            }
            players.forEach(TestPlayers::leave);
        }
    }

    @GameTest(template = T, batch = "crew_found")
    public static void fonderPaieLePrixEtRefuseUnSosie(GameTestHelper h) {
        try (Cast t = new Cast(h)) {
            ServerPlayer a = t.join("Ca"), b = t.join("Cb");
            long before = t.balance(a.getUUID());
            Crew c = t.found(a, "Éclat");
            t.check(t.balance(a.getUUID()) == before - CrewConfig.foundCents(), "prix");
            t.check(c.captain().id().equals(a.getUUID()) && a.getUUID().equals(c.captain().id()), "Capitaine");
            // critère 63
            before = t.balance(b.getUUID());
            t.no(t.crews.found(b, "ECLAT  " + t.suffix.toUpperCase(), "ZZZ", Crest.DEFAULT), "name_taken");
            t.no(t.crews.found(b, "Autre " + t.suffix, t.tag("Éclat").toLowerCase(), Crest.DEFAULT), "tag_taken");
            t.check(t.balance(b.getUUID()) == before, "un refus a coûté");
            t.no(t.crews.found(a, "Second " + t.suffix, "QQQ", Crest.DEFAULT), "already_in_crew");
            // trop pauvre : rien n'est créé
            EconomyService.get(a.server).debit(b.getUUID(), before, TxType.ADMIN, "essai");
            t.no(t.crews.found(b, "Pauvre " + t.suffix, "PPP", Crest.DEFAULT), "too_poor");
            t.check(t.crews.byName("Pauvre " + t.suffix).isEmpty(), "Équipage créé sans payer");
        }
        h.succeed();
    }

    @GameTest(template = T, batch = "crew_members")
    public static void inviterPromouvoirExclure(GameTestHelper h) {
        try (Cast t = new Cast(h)) {
            ServerPlayer a = t.join("Ma"), b = t.join("Mb"), c = t.join("Mc"), x = t.join("Mx");
            Crew crew = t.found(a, "Marins");
            t.no(t.crews.join(b, crew.id()), "not_invited");
            t.enter(a, b);
            t.enter(a, c);
            t.check(crew.member(b.getUUID()).orElseThrow().rank() == CrewRank.RECRUIT, "arrivée en Recrue");
            t.no(t.crews.invite(b, x.getUUID(), "x"), "no_right");
            t.no(t.crews.kick(b, c.getUUID()), "no_right");
            t.ok(t.crews.setRank(a, b.getUUID(), CrewRank.SECOND));
            t.ok(t.crews.setRank(a, c.getUUID(), CrewRank.SECOND));
            t.no(t.crews.kick(b, c.getUUID()), "rank_too_high");
            t.no(t.crews.kick(b, a.getUUID()), "rank_too_high");
            t.no(t.crews.setRank(b, c.getUUID(), CrewRank.RECRUIT), "no_right");
            t.no(t.crews.setRight(b, CrewRank.SECOND, CrewRight.MANAGE, true), "captain_only");
            // même avec le droit de diriger, un Second ne se fait pas Capitaine et ne touche pas à son égal
            t.ok(t.crews.setRight(a, CrewRank.SECOND, CrewRight.MANAGE, true));
            t.no(t.crews.setRank(b, c.getUUID(), CrewRank.RECRUIT), "rank_too_high");
            t.no(t.crews.leave(a), "captain_leave");
            t.ok(t.crews.kick(a, c.getUUID()));
            t.check(!CrewIndex.sameCrew(a.getUUID(), c.getUUID()) && t.crews.of(c.getUUID()).isEmpty(), "exclu encore membre");
            t.ok(t.crews.transfer(a, b.getUUID()));
            t.check(crew.captain().id().equals(b.getUUID()), "commandement");
            t.check(crew.members().stream().filter(m -> m.rank() == CrewRank.CAPTAIN).count() == 1, "un seul Capitaine");
            t.ok(t.crews.leave(a));
        }
        h.succeed();
    }

    @GameTest(template = T, batch = "crew_full")
    public static void complet(GameTestHelper h) {
        try (Cast t = new Cast(h)) {
            ServerPlayer a = t.join("Fa");
            Crew crew = t.found(a, "Pleins");
            for (int i = 1; i < CrewConfig.maxMembers(); i++) {
                t.enter(a, t.join("F" + i));
            }
            ServerPlayer x = t.join("Fx");
            t.no(t.crews.invite(a, x.getUUID(), "x"), "full");
            t.check(crew.members().size() == CrewConfig.maxMembers(), "taille");
        }
        h.succeed();
    }

    @GameTest(template = T, batch = "crew_apply")
    public static void candidatureSeulementSiOuvert(GameTestHelper h) {
        try (Cast t = new Cast(h)) {
            ServerPlayer a = t.join("Pa"), b = t.join("Pb");
            Crew crew = t.found(a, "Portes");
            t.ok(t.crews.setFlags(a, true, false, false));
            t.ok(t.crews.join(b, crew.id()));
            t.check(t.crews.of(b.getUUID()).isEmpty() && crew.applications().size() == 1, "candidature");
            // une candidature périmée ne s'accepte plus
            CrewService.setClockForTest(Clock.offset(Clock.systemUTC(), Duration.ofDays(8)));
            t.no(t.crews.acceptApplication(a, b.getUUID()), "unknown_application");
            CrewService.setClockForTest(null);
            t.ok(t.crews.join(b, crew.id()));
            t.ok(t.crews.acceptApplication(a, b.getUUID()));
            t.check(CrewIndex.sameCrew(a.getUUID(), b.getUUID()), "pas entré");
        }
        h.succeed();
    }

    /** Critère 61. */
    @GameTest(template = T, batch = "crew_vault")
    public static void laCaisseRespectePlafondEtResteHorsClassement(GameTestHelper h) {
        try (Cast t = new Cast(h)) {
            ServerPlayer a = t.join("Va"), b = t.join("Vb");
            Crew crew = t.found(a, "Coffre");
            t.enter(a, b);
            EconomyService eco = EconomyService.get(a.server);
            long total = t.balance(a.getUUID()) + t.balance(b.getUUID());
            t.ok(t.crews.deposit(a, 300_000, "réserve"));
            t.no(t.crews.withdraw(b, 100, ""), "no_right");
            t.ok(t.crews.setRank(a, b.getUUID(), CrewRank.SECOND));
            t.ok(t.crews.setCap(a, CrewRank.SECOND, 50_000));
            t.ok(t.crews.withdraw(b, 30_000, "pioches"));
            t.no(t.crews.withdraw(b, 20_001, ""), "over_cap");
            t.ok(t.crews.withdraw(b, 20_000, ""));
            t.no(t.crews.withdraw(b, 1, ""), "over_cap");
            // descendre puis remonter en grade ne rend pas le plafond
            t.ok(t.crews.setRank(a, b.getUUID(), CrewRank.RECRUIT));
            t.ok(t.crews.setRank(a, b.getUUID(), CrewRank.SECOND));
            t.no(t.crews.withdraw(b, 1, ""), "over_cap");
            CrewService.setClockForTest(Clock.offset(Clock.systemUTC(), Duration.ofDays(1)));
            t.ok(t.crews.withdraw(b, 50_000, ""));
            CrewService.setClockForTest(null);
            t.no(t.crews.withdraw(a, 10_000_000, ""), "vault_poor");
            t.check(t.crews.vault(crew) == 200_000, "Caisse : " + t.crews.vault(crew));
            t.check(t.balance(a.getUUID()) + t.balance(b.getUUID()) + t.crews.vault(crew) == total, "argent créé ou perdu");
            t.check(crew.ledger().size() == 4 && crew.ledger().get(3).reason().equals("réserve")
                    && crew.ledger().get(2).who().equals(b.getGameProfile().getName()), "historique");
            t.check(eco.top(10_000, id -> false).stream().noneMatch(e -> e.name().equals(crew.name())), "Caisse dans /baltop");
            t.check(eco.findByName(crew.name()).isEmpty() && !eco.knownNames().contains(crew.name()), "Caisse visible par /pay");
            // la Caisse reste un compte commun après une relecture
            EconomyService again = EconomyService.load(eco.save(new net.minecraft.nbt.CompoundTag()));
            t.check(again.isShared(crew.id()) && again.balance(crew.id()) == 200_000, "relecture de la Caisse");
        }
        h.succeed();
    }

    @GameTest(template = T, batch = "crew_dissolve")
    public static void dissoudreRendLaCaisseAuCapitaine(GameTestHelper h) {
        try (Cast t = new Cast(h)) {
            ServerPlayer a = t.join("Da"), b = t.join("Db"), c = t.join("Dc");
            Crew crew = t.found(a, "Dernier"), other = t.found(c, "Voisin");
            t.enter(a, b);
            t.ok(t.crews.ally(a, other.id()));
            t.ok(t.crews.ally(c, crew.id()));
            t.check(CrewIndex.allied(b.getUUID(), c.getUUID()), "alliance");
            t.ok(t.crews.deposit(b, 5_000, ""));
            long before = t.balance(a.getUUID());
            t.no(t.crews.dissolve(b, crew.name()), "captain_only");
            t.no(t.crews.dissolve(a, "autre chose"), "confirm_name");
            t.ok(t.crews.dissolve(a, crew.name()));
            t.check(t.balance(a.getUUID()) == before + 5_000, "Caisse perdue");
            t.check(t.crews.of(b.getUUID()).isEmpty() && t.crews.byId(crew.id()).isEmpty(), "Équipage restant");
            t.check(other.allies().isEmpty() && !CrewIndex.allied(c.getUUID(), a.getUUID()), "alliance fantôme");
            t.check(!EconomyService.get(a.server).isShared(crew.id()), "compte de Caisse restant");
        }
        h.succeed();
    }

    @GameTest(template = T, batch = "crew_absent")
    public static void leSecondReprendUnCommandementAbandonne(GameTestHelper h) {
        try (Cast t = new Cast(h)) {
            ServerPlayer a = t.join("Aa"), b = t.join("Ab");
            Crew crew = t.found(a, "Absent");
            t.enter(a, b);
            t.ok(t.crews.setRank(a, b.getUUID(), CrewRank.SECOND));
            CrewService.setClockForTest(Clock.offset(Clock.systemUTC(), Duration.ofDays(31)));
            t.no(t.crews.takeOver(b), "captain_present");
            TestPlayers.leave(a);
            CrewService.setClockForTest(Clock.offset(Clock.systemUTC(), Duration.ofDays(29)));
            t.no(t.crews.takeOver(b), "captain_present");
            CrewService.setClockForTest(Clock.offset(Clock.systemUTC(), Duration.ofDays(31)));
            t.ok(t.crews.takeOver(b));
            t.check(crew.captain().id().equals(b.getUUID()), "commandement");
        }
        h.succeed();
    }

    /** Critère 62 (épée, flèche, potion, loup) ; les autres joueurs se battent comme avant. */
    @GameTest(template = T, batch = "crew_pvp")
    public static void lesMembresNeSeBlessentPas(GameTestHelper h) {
        try (Cast t = new Cast(h)) {
            ServerPlayer a = t.join("Ta"), b = t.join("Tb"), x = t.join("Tx");
            Crew crew = t.found(a, "Trêve");
            t.enter(a, b);
            // le serveur d'essai coupe le PvP par défaut
            a.server.setPvpAllowed(true);
            t.check(!hurt(a, b), "épée entre membres");
            t.check(hurt(x, b) && hurt(a, x), "le PvP avec les autres a changé");
            t.check(!shot(a, b) && shot(x, b), "flèche");
            t.check(!b.addEffect(new MobEffectInstance(MobEffects.POISON, 100), a), "poison entre membres");
            t.check(b.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100), a), "un effet bénéfique est refusé");
            t.check(x.addEffect(new MobEffectInstance(MobEffects.POISON, 100), a), "poison sur un autre joueur");
            t.check(!attack(b, b.damageSources().mobAttack(wolf(h, a))), "le loup d'un membre mord");
            t.check(attack(b, b.damageSources().mobAttack(wolf(h, x))), "le loup d'un autre ne mord plus");
            // Capitaine : tirs rouverts
            t.ok(t.crews.setFlags(a, false, true, false));
            t.check(hurt(a, b), "tirs rouverts sans effet");
            // alliés : protégés seulement si demandé
            Crew other = t.found(x, "Pacte");
            t.ok(t.crews.ally(a, other.id()));
            t.ok(t.crews.ally(x, crew.id()));
            t.check(hurt(a, x), "alliés protégés sans le demander");
            t.ok(t.crews.setFlags(a, false, true, true));
            t.check(!hurt(a, x) && !hurt(x, a), "alliés non protégés");
        }
        h.succeed();
    }

    /** Critère 62 : les vraies balles, les tourelles et les blocs de SecurityCraft. Sans objet hors du pack. */
    @GameTest(template = T, batch = "crew_pack", timeoutTicks = 600)
    public static void armesDuPackEntreMembres(GameTestHelper h) {
        if (!net.minecraftforge.fml.ModList.get().isLoaded("tacz")) {
            h.succeed();
            return;
        }
        Cast t = new Cast(h);
        ServerPlayer a = t.join("Ba"), b = t.join("Bb"), x = t.join("Bx");
        t.found(a, "Salve");
        t.enter(a, b);
        a.server.setPvpAllowed(true);
        for (int dx = -1; dx <= 1; dx++) {
            h.getLevel().setChunkForced(FIELD.x + dx, FIELD.z, true);
            h.getLevel().getChunk(FIELD.x + dx, FIELD.z);
        }
        // b au milieu, son coéquipier à l'est, l'étranger à l'ouest
        line(h, a, b, x);
        whenTicking(h, b, 100, () -> shootOut(h, t, a, b, x));
    }

    /** Un terrain rechargé n'anime ses entités qu'après quelques instants : une balle tirée avant reste figée. */
    private static void whenTicking(GameTestHelper h, ServerPlayer p, int tries, Runnable then) {
        if (tries == 0 || h.getLevel().isPositionEntityTicking(p.blockPosition())) {
            then.run();
        } else {
            h.runAfterDelay(2, () -> whenTicking(h, p, tries - 1, then));
        }
    }

    private static void shootOut(GameTestHelper h, Cast t, ServerPlayer a, ServerPlayer b, ServerPlayer x) {
        // plusieurs tirs de près : une arme tenue à la hanche se disperse
        boolean[] hurt = new boolean[2];
        for (int i = 0; i < 8; i++) {
            boolean mate = i < 4;
            h.runAfterDelay(20 + i * 10, () -> guard(t, () -> {
                // l'accueil d'un nouveau joueur le ramène au spawn un instant après son entrée
                line(h, a, b, x);
                ready(b);
                TaczGuns.shoot(mate ? a : x, "glock_17", 10, mate ? 90 : -90);
            }));
            h.runAfterDelay(28 + i * 10, () -> hurt[mate ? 0 : 1] |= b.getHealth() < b.getMaxHealth());
        }
        h.runAfterDelay(110, () -> guard(t, () -> {
            t.check(!hurt[0], "la balle d'un membre blesse");
            t.check(hurt[1], "la balle d'un étranger ne blesse plus : l'essai ne prouve rien (terrain animé : " + h.getLevel().isPositionEntityTicking(b.blockPosition()) + ")");
            if (net.minecraftforge.fml.ModList.get().isLoaded("tacz_turrets")) {
                net.minecraft.world.entity.Entity turret = net.minecraftforge.registries.ForgeRegistries.ENTITY_TYPES.getEntries().stream()
                        .filter(e -> e.getKey().location().getNamespace().equals("tacz_turrets")).map(e -> e.getValue().create(h.getLevel()))
                        .filter(e -> e != null && Reflect.type("com.entropy.tacz_turrets.turret.TurretEntity").isInstance(e)).findFirst().orElseThrow();
                Reflect.set(turret, "owner", a.getUUID());
                t.check((boolean) Reflect.call(turret, "isAlliedWithOwner", b), "la tourelle vise un coéquipier");
                t.check(!(boolean) Reflect.call(turret, "isAlliedWithOwner", x), "la tourelle épargne un étranger");
            }
            if (net.minecraftforge.fml.ModList.get().isLoaded("securitycraft")) {
                Class<?> teams = Reflect.type("net.geforcemods.securitycraft.util.TeamUtils");
                t.check((boolean) Reflect.call(teams, "areOnSameTeam", owner(a), owner(b)), "SecurityCraft ignore l'Équipage");
                t.check(!(boolean) Reflect.call(teams, "areOnSameTeam", owner(a), owner(x)), "SecurityCraft ouvre à un étranger");
            }
            free(h);
            t.close();
            h.succeed();
        }));
    }

    private static void free(GameTestHelper h) {
        for (int dx = -1; dx <= 1; dx++) {
            h.getLevel().setChunkForced(FIELD.x + dx, FIELD.z, false);
        }
    }

    private static final net.minecraft.world.level.ChunkPos FIELD = new net.minecraft.world.level.ChunkPos(3800, 3800);

    private static Object owner(ServerPlayer p) {
        return Reflect.make("net.geforcemods.securitycraft.api.Owner", p.getGameProfile().getName(), p.getUUID().toString());
    }

    private static void line(GameTestHelper h, ServerPlayer a, ServerPlayer b, ServerPlayer x) {
        place(b, h, 0);
        place(a, h, 2);
        place(x, h, -2);
    }

    private static void place(ServerPlayer p, GameTestHelper h, int dx) {
        // loin de l'arène : dans le pack, elle est dans la zone du spawn, sans combat
        net.minecraft.core.BlockPos at = new net.minecraft.core.BlockPos(FIELD.getMinBlockX() + 8, 200, FIELD.getMinBlockZ() + 8);
        p.absMoveTo(at.getX() + dx + .5, at.getY(), at.getZ() + .5, 0, 0);
        p.setOldPosAndRot();
        p.setNoGravity(true);
    }

    private static void ready(ServerPlayer p) {
        p.setHealth(p.getMaxHealth());
        p.invulnerableTime = 0;
        // un joueur qui vient d'entrer est invulnérable trois secondes
        net.minecraftforge.fml.util.ObfuscationReflectionHelper.setPrivateValue(ServerPlayer.class, p, 0, "f_8921_");
    }

    private static void guard(Cast t, Runnable step) {
        try {
            step.run();
        } catch (RuntimeException e) {
            free(t.h);
            t.close();
            throw e instanceof net.minecraft.gametest.framework.GameTestAssertException ? e : new net.minecraft.gametest.framework.GameTestAssertException(e.toString());
        }
    }

    private static Wolf wolf(GameTestHelper h, ServerPlayer owner) {
        Wolf wolf = new Wolf(EntityType.WOLF, h.getLevel());
        wolf.setPos(owner.position());
        wolf.tame(owner);
        return wolf;
    }

    private static boolean attack(ServerPlayer victim, net.minecraft.world.damagesource.DamageSource source) {
        victim.setHealth(victim.getMaxHealth());
        victim.invulnerableTime = 0;
        // un joueur qui vient d'entrer est invulnérable trois secondes
        net.minecraftforge.fml.util.ObfuscationReflectionHelper.setPrivateValue(ServerPlayer.class, victim, 0, "f_8921_");
        boolean hit = victim.hurt(source, 2);
        victim.setHealth(victim.getMaxHealth());
        return hit;
    }

    private static boolean hurt(ServerPlayer from, ServerPlayer to) {
        return attack(to, to.damageSources().playerAttack(from));
    }

    private static boolean shot(ServerPlayer from, ServerPlayer to) {
        return attack(to, to.damageSources().arrow(new Arrow(from.level(), from), from));
    }

    /** Critère 59, et aucune récompense donnée deux fois. */
    @GameTest(template = T, batch = "crew_chronicles")
    public static void progressionRepriseEtJamaisDeDoubleRecompense(GameTestHelper h) {
        ChronicleTestData.install(ChronicleTestData.quest("gt_avant", COMMAND, COINS), ChronicleTestData.quest("gt_pendant", COMMAND, COINS),
                ChronicleTestData.quest("gt_jamais", COMMAND, COINS));
        try (Cast t = new Cast(h)) {
            ServerPlayer a = t.join("Qa"), b = t.join("Qb");
            ChroniclesService s = ChroniclesService.get(a.server);
            s.completeCommandObjective(a, "gt_avant", null);
            Crew crew = t.found(a, "Quête");
            t.check(s.teamOf(a.getUUID()).equals(crew.id()), "la progression ne suit pas l'Équipage");
            t.check(s.status(a.getUUID(), "gt_avant") == QuestStatus.COMPLETE, "progression du fondateur perdue");
            t.enter(a, b);
            t.check(s.status(b.getUUID(), "gt_avant") == QuestStatus.COMPLETE, "le nouveau ne voit pas la progression");
            t.check(!s.claimable(b.getUUID(), "gt_avant") && s.claim(b, "gt_avant") == ClaimResult.ALREADY_CLAIMED, "le nouveau réclame l'ancien");
            t.check(s.claim(a, "gt_avant") == ClaimResult.OK, "le fondateur ne réclame plus sa quête");
            s.completeCommandObjective(b, "gt_pendant", null);
            t.check(s.claim(a, "gt_pendant") == ClaimResult.OK && s.claim(b, "gt_pendant") == ClaimResult.OK, "réclamation commune");
            s.completeCommandObjective(a, "gt_jamais", null);
            // partir : ce qu'on a réclamé reste fini
            t.ok(t.crews.leave(b));
            t.check(s.status(b.getUUID(), "gt_pendant") == QuestStatus.COMPLETE, "quête réclamée perdue au départ");
            t.check(s.claim(b, "gt_pendant") == ClaimResult.ALREADY_CLAIMED, "seconde récompense au départ");
            t.check(s.status(b.getUUID(), "gt_avant") != QuestStatus.COMPLETE, "progression emportée");
            // fini mais pas réclamé : la récompense part au courrier, une seule fois
            t.check(MailService.get(b.server).inbox(b.getUUID()).stream().filter(m -> m.cents() > 0).count() == 1, "récompense oubliée au départ");
            t.check(s.claim(b, "gt_jamais") == ClaimResult.ALREADY_CLAIMED, "récompense envoyée et encore réclamable");
            // revenir ne rouvre rien
            t.enter(a, b);
            t.check(s.claimAll(b) == 0, "revenir rend des récompenses");
            t.ok(t.crews.dissolve(a, crew.name()));
            t.check(s.claimAll(a) == 0 && s.claim(a, "gt_avant") == ClaimResult.ALREADY_CLAIMED, "dissoudre rend des récompenses");
        } finally {
            ChronicleTestData.restore();
        }
        h.succeed();
    }

    @GameTest(template = T, batch = "crew_repeat")
    public static void uneRepetableNePaieQuUneFoisParFois(GameTestHelper h) {
        ChronicleTestData.install(ChronicleTestData.quest("gt_rep", COMMAND, COINS + "'repeatable':true,'repeat_cooldown_seconds':3600,"));
        ChroniclesService s = ChroniclesService.get(h.getLevel().getServer());
        try (Cast t = new Cast(h)) {
            ServerPlayer a = t.join("Ra");
            s.completeCommandObjective(a, "gt_rep", null);
            t.check(s.claim(a, "gt_rep") == ClaimResult.OK, "première");
            ChroniclesService.setClockForTest(Clock.offset(Clock.systemUTC(), Duration.ofHours(3)));
            Crew crew = t.found(a, "Rondes");
            t.check(s.claim(a, "gt_rep") != ClaimResult.OK, "fonder rend la récompense");
            s.completeCommandObjective(a, "gt_rep", null);
            t.check(s.claim(a, "gt_rep") == ClaimResult.OK, "deuxième fois, vraiment refaite");
            ChroniclesService.setClockForTest(Clock.offset(Clock.systemUTC(), Duration.ofHours(6)));
            t.ok(t.crews.dissolve(a, crew.name()));
            t.check(s.claim(a, "gt_rep") != ClaimResult.OK, "dissoudre rend la récompense");
        } finally {
            ChroniclesService.setClockForTest(Clock.systemUTC());
            ChronicleTestData.restore();
        }
        h.succeed();
    }

    @GameTest(template = T, batch = "crew_contract")
    public static void leContratCommunPaieLaCaisseEtLesParticipants(GameTestHelper h) {
        try (Cast t = new Cast(h)) {
            ServerPlayer a = t.join("Ka"), b = t.join("Kb"), idle = t.join("Ki");
            Crew crew = t.found(a, "Labeur");
            t.enter(a, b);
            t.enter(a, idle);
            CrewContracts contracts = CrewContracts.get(a.server);
            Contract c = contracts.startForTest(crew, new ContractDraft(SkyzerOrder.SEVE, ContractPeriod.WEEKLY, ContractType.HUNT,
                    TargetKind.ENTITY, "minecraft:zombie", 40, Difficulty.EASY, false, 1));
            t.check(c.required == 100, "40 × (1 + 2 × 0,75) = 100, reçu " + c.required);
            ReputationService rep = ReputationService.get(a.server);
            long idleBefore = rep.get(idle.getUUID(), SkyzerOrder.SEVE), bBefore = rep.get(b.getUUID(), SkyzerOrder.SEVE);
            CrewContracts.onProgress(a, ContractType.HUNT, TargetKind.ENTITY, "minecraft:creeper", 500);
            t.check(c.progress == 0, "mauvaise cible comptée");
            CrewContracts.onProgress(a, ContractType.HUNT, TargetKind.ENTITY, "minecraft:zombie", 60);
            CrewContracts.onProgress(idle, ContractType.HUNT, TargetKind.ENTITY, "minecraft:zombie", 1);
            CrewContracts.onProgress(b, ContractType.HUNT, TargetKind.ENTITY, "minecraft:zombie", 500);
            t.check(c.completed && c.progress == 100, "avancée " + c.progress);
            long vault = t.crews.vault(crew);
            t.check(vault > 0, "rien en Caisse");
            t.check(rep.get(b.getUUID(), SkyzerOrder.SEVE) > bBefore, "réputation du participant");
            t.check(rep.get(idle.getUUID(), SkyzerOrder.SEVE) == idleBefore, "réputation sans participer");
            CrewContracts.onProgress(b, ContractType.HUNT, TargetKind.ENTITY, "minecraft:zombie", 500);
            t.check(t.crews.vault(crew) == vault && contracts.current(crew) == c, "second paiement ou second tirage");
            // livraison : prise dans l'inventaire, jamais plus que nécessaire
            Contract d = contracts.startForTest(crew, new ContractDraft(SkyzerOrder.SEVE, ContractPeriod.WEEKLY, ContractType.DELIVERY,
                    TargetKind.ITEM, "minecraft:oak_log", 4, Difficulty.EASY, false, 1));
            a.getInventory().add(new ItemStack(Items.OAK_LOG, 64));
            t.check(contracts.deliver(a) == d.required && a.getInventory().countItem(Items.OAK_LOG) == 64 - d.required, "livraison");
        }
        h.succeed();
    }

    @GameTest(template = T, batch = "crew_contract_change")
    public static void leContratCommunSeChangeUneFoisParSemaine(GameTestHelper h) {
        try (Cast t = new Cast(h)) {
            fr.eriniumgroup.skyzer.contracts.collect.ContractPoolCache.setForTest(
                    fr.eriniumgroup.skyzer.gametest.contracts.ContractsGameTests.itemPools());
            ServerPlayer a = t.join("Va"), b = t.join("Vb");
            Crew crew = t.found(a, "Volte");
            t.enter(a, b);
            CrewContracts contracts = CrewContracts.get(a.server);
            ContractDraft wood = new ContractDraft(SkyzerOrder.SEVE, ContractPeriod.WEEKLY, ContractType.DELIVERY,
                    TargetKind.ITEM, "minecraft:oak_log", 40, Difficulty.EASY, false, 1);
            Contract c = contracts.startForTest(crew, wood);
            t.check(!contracts.change(b).ok(), "un membre sans droit a changé le Contrat");
            t.check(!contracts.change(a).ok() && contracts.current(crew) == c, "changé sans argent en Caisse");
            t.crews.earn(crew, 50_000, fr.eriniumgroup.skyzer.economy.TxType.REWARD, "contract", "");
            c.progress = 1;
            t.check(!contracts.change(a).ok(), "changé alors qu'il est commencé");
            c.progress = 0;
            t.check(contracts.change(a).ok() && contracts.current(crew) != c, "changement refusé");
            t.check(!contracts.current(crew).target.equals("minecraft:oak_log"), "même cible");
            t.check(t.crews.vault(crew) == 40_000, "Caisse " + t.crews.vault(crew));
            t.check(!contracts.change(a).ok(), "deux changements la même semaine");
        } finally {
            fr.eriniumgroup.skyzer.contracts.collect.ContractPoolCache.setForTest(fr.eriniumgroup.skyzer.contracts.gen.ContractPools.EMPTY);
        }
        h.succeed();
    }

    @GameTest(template = T, batch = "crew_chat")
    public static void laDiscussionResteEntreMembres(GameTestHelper h) {
        try (Cast t = new Cast(h)) {
            ServerPlayer a = t.join("Ga"), b = t.join("Gb"), c = t.join("Gc"), x = t.join("Gx");
            t.found(a, "Bavard");
            t.enter(a, b);
            t.enter(a, c);
            IgnoreService.get(a.server).toggle(c.getUUID(), a.getUUID());
            t.players.forEach(TestPlayers::systemMessages);
            t.check(CrewChat.send(a, "cap au nord"), "non envoyé");
            t.check(heard(b, "cap au nord"), "membre sans message");
            t.check(!heard(c, "cap au nord"), "/ignore sans effet");
            t.check(!heard(x, "cap au nord"), "message lu hors de l'Équipage");
            t.check(b.getDisplayName().getString().contains("[" + t.crews.of(b.getUUID()).orElseThrow().tag() + "]"), "sigle absent du nom");
            t.check(!x.getDisplayName().getString().contains("["), "sigle sans Équipage");
        }
        h.succeed();
    }

    private static boolean heard(ServerPlayer p, String text) {
        return TestPlayers.systemMessages(p).stream().anyMatch(m -> m.getString().contains(text));
    }

    @GameTest(template = T, batch = "crew_screen")
    public static void lEcranDitCeQueLeJoueurPeutFaire(GameTestHelper h) {
        try (Cast t = new Cast(h)) {
            ServerPlayer a = t.join("Ea"), b = t.join("Eb");
            JsonObject alone = CrewScreen.state(a, null);
            t.check(!alone.has("crew") && alone.has("price"), "écran sans Équipage");
            Crew crew = t.found(a, "Vitrine");
            t.ok(t.crews.invite(a, b.getUUID(), "b"));
            t.check(CrewScreen.state(b, null).getAsJsonArray("invites").size() == 1, "invitation non montrée");
            t.ok(t.crews.join(b, crew.id()));
            JsonObject captain = CrewScreen.state(a, null).getAsJsonObject("crew"), recruit = CrewScreen.state(b, null).getAsJsonObject("crew");
            t.check(captain.getAsJsonObject("me").get("manage").getAsBoolean() && captain.has("invited"), "Capitaine");
            t.check(!recruit.getAsJsonObject("me").get("withdraw").getAsBoolean() && !recruit.has("invited"), "la Recrue voit trop");
            t.check(captain.getAsJsonArray("members").size() == 2, "membres");
        }
        h.succeed();
    }
}
