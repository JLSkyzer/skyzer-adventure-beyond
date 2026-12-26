package fr.eriniumgroup.skyzer.gametest.domain;

import fr.eriniumgroup.skyzer.crew.Crest;
import fr.eriniumgroup.skyzer.crew.Crew;
import fr.eriniumgroup.skyzer.crew.CrewResult;
import fr.eriniumgroup.skyzer.crew.CrewService;
import fr.eriniumgroup.skyzer.domain.Domain;
import fr.eriniumgroup.skyzer.domain.DomainAccess;
import fr.eriniumgroup.skyzer.domain.DomainAction;
import fr.eriniumgroup.skyzer.domain.DomainContent;
import fr.eriniumgroup.skyzer.domain.DomainResult;
import fr.eriniumgroup.skyzer.domain.DomainService;
import fr.eriniumgroup.skyzer.domain.Relation;
import fr.eriniumgroup.skyzer.domain.UpkeepRules;
import fr.eriniumgroup.skyzer.economy.EconomyService;
import fr.eriniumgroup.skyzer.economy.TxType;
import fr.eriniumgroup.skyzer.gametest.TestPlayers;
import fr.eriniumgroup.skyzer.mail.Mail;
import fr.eriniumgroup.skyzer.mail.MailService;
import fr.eriniumgroup.skyzer.protection.guard.Actor;
import fr.eriniumgroup.skyzer.protection.guard.TerrainGuard;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/** Joueurs et terres d'un essai ; tout disparaît à la fin. */
final class DomainCast implements AutoCloseable {

    private static final AtomicInteger NEXT = new AtomicInteger();

    final GameTestHelper h;
    final ServerLevel level;
    final DomainService domains;
    final CrewService crews;
    final List<ServerPlayer> players = new ArrayList<>();
    final String suffix = Long.toString(System.nanoTime() % 1_000_000, 36);

    DomainCast(GameTestHelper h) {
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

    /** Un sol de pierre loin des autres essais. Le monde du pack est gardé d'un lancement à l'autre : la Balise d'avant y est encore. */
    BlockPos land() {
        int n = NEXT.getAndIncrement();
        BlockPos at = new BlockPos((9000 + n % 16 * 24) * 16 + 8, 100, (9000 + n / 16 * 24) * 16 + 8);
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-8, -1, -8), at.offset(8, 6, 8))) {
            if (!level.isEmptyBlock(p)) {
                level.setBlock(p, Blocks.AIR.defaultBlockState(), 2 | 16 | 32);
            }
        }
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
                if (domains.byId(d.id()).isPresent()) {
                    domains.staffRelease(d, "essai"); // des Parcelles prises : la seconde demande n'attend pas
                }
            }
        }
        for (Crew c : List.copyOf(crews.all())) {
            if (players.stream().anyMatch(p -> c.member(p.getUUID()).isPresent())) {
                crews.staffDissolve(c);
            }
        }
        players.forEach(TestPlayers::leave);
    }

    /** Le solde devient exactement cette somme. */
    void purse(ServerPlayer p, long cents) {
        EconomyService e = EconomyService.get(p.server);
        e.debit(p.getUUID(), e.balance(p.getUUID()), TxType.ADMIN, "essai");
        e.credit(p.getUUID(), cents, TxType.ADMIN, "essai");
    }

    void days(int n) {
        domains.pass(n * UpkeepRules.DAY);
    }

    /** Courriers reçus sous cette clé, sans « skyzer_beyond.domain.mail. ». */
    List<Mail> mails(ServerPlayer p, String key) {
        return MailService.get(p.server).inbox(p.getUUID()).stream().filter(m -> m.subject().getContents() instanceof TranslatableContents c
                && c.getKey().equals("skyzer_beyond.domain.mail." + key)).toList();
    }

    void near(ServerPlayer p, BlockPos at) {
        p.absMoveTo(at.getX() + .5, at.getY(), at.getZ() + .5);
    }

    /** Clic droit vrai, main vide ou non ; vrai si un conteneur s'est ouvert. */
    boolean opens(ServerPlayer p, BlockPos at) {
        near(p, at.offset(1, 0, 1));
        p.closeContainer();
        p.gameMode.useItemOn(p, level, p.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false));
        boolean open = p.containerMenu != p.inventoryMenu;
        p.closeContainer();
        return open;
    }

    static long c(BlockPos p, int dx, int dz) {
        return ChunkPos.asLong((p.getX() >> 4) + dx, (p.getZ() >> 4) + dz);
    }
}
