package fr.eriniumgroup.skyzer.gametest.codex;

import com.google.gson.JsonObject;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.codex.CodexConfig;
import fr.eriniumgroup.skyzer.codex.CodexContent;
import fr.eriniumgroup.skyzer.codex.daily.DailyConfig;
import fr.eriniumgroup.skyzer.codex.daily.DailyData;
import fr.eriniumgroup.skyzer.codex.daily.DailyPeriod;
import fr.eriniumgroup.skyzer.codex.daily.DailyService;
import fr.eriniumgroup.skyzer.codex.daily.DailyService.DailyResult;
import fr.eriniumgroup.skyzer.codex.daily.StreakState;
import fr.eriniumgroup.skyzer.economy.EconomyService;
import fr.eriniumgroup.skyzer.gametest.TestPlayers;
import fr.eriniumgroup.skyzer.mail.MailKind;
import fr.eriniumgroup.skyzer.mail.MailService;
import fr.eriniumgroup.skyzer.sceau.SceauAuthenticatedEvent;
import fr.eriniumgroup.skyzer.web.WebActionRouter;
import fr.eriniumgroup.skyzer.web.WebSessions;
import fr.eriniumgroup.skyzer.web.packet.C2SWebAction;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.function.Consumer;

import static fr.eriniumgroup.skyzer.gametest.codex.CodexTestSupport.check;
import static fr.eriniumgroup.skyzer.gametest.codex.CodexTestSupport.click;
import static fr.eriniumgroup.skyzer.gametest.codex.CodexTestSupport.received;

/** Récompense de connexion et Autel (M9), horloge fixe à Paris, changement de jour à 06:00. */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DailyGameTests {

    private static final String EMPTY = "empty3x3x3";
    private static final String BATCH = "m9_daily";
    private static final ZoneId PARIS = ZoneId.of("Europe/Paris");
    private static final String DAY = "2026-12-09T12:00";
    private static final String REMINDER = "skyzer_beyond.daily.reminder";

    private DailyGameTests() {}

    private static void at(String local) {
        DailyService.setClockForTest(Clock.fixed(LocalDateTime.parse(local).atZone(PARIS).toInstant(), ZoneOffset.UTC));
    }

    private static void with(GameTestHelper h, String name, Consumer<ServerPlayer> test) {
        CodexConfig.DAILY_TIMEZONE.set("Europe/Paris");
        CodexConfig.DAILY_RESET_TIME.set("06:00");
        at(DAY);
        ServerPlayer p = TestPlayers.join(h, name);
        try {
            DailyData.get(p.server).put(p.getUUID(), DailyData.Entry.NONE);
            p.getInventory().clearContent();
            test.accept(p);
        } finally {
            TestPlayers.leave(p);
            DailyService.setClockForTest(null);
            CodexConfig.DAILY_ENABLED.set(true);
            CodexConfig.DAILY_TIMEZONE.set("");
        }
        h.succeed();
    }

    private static long balance(ServerPlayer p) {
        return EconomyService.get(p.server).balance(p.getUUID());
    }

    private static DailyResult claim(ServerPlayer p) {
        return DailyService.get(p.server).claim(p);
    }

    /** Place l'état : dernière réclamation il y a {@code daysAgo} jours au rang {@code index}. */
    private static void claimedAgo(ServerPlayer p, int daysAgo, int index) {
        long today = DailyPeriod.dayKey(LocalDateTime.parse(DAY).atZone(PARIS).toInstant(), PARIS,
                DailyConfig.resetTime());
        DailyData.get(p.server).put(p.getUUID(), new DailyData.Entry(new StreakState(today - daysAgo, index), 3, 3));
    }

    private static int index(ServerPlayer p) {
        return DailyData.get(p.server).entry(p.getUUID()).state().lastIndex();
    }

    @GameTest(template = EMPTY, batch = BATCH)
    public static void claimTwoConsecutiveDays(GameTestHelper h) {
        with(h, "m9_deuxjours", p -> {
            long before = balance(p);
            check(claim(p) == DailyResult.OK && index(p) == 0, "premier jour");
            check(claim(p) == DailyResult.ALREADY_CLAIMED, "deux fois le même jour");
            at("2026-12-10T12:00");
            check(claim(p) == DailyResult.OK && index(p) == 1, "deuxième jour");
            check(balance(p) == before + 300, "solde");
        });
    }

    @GameTest(template = EMPTY, batch = BATCH)
    public static void claimTwiceSameDayRefused(GameTestHelper h) {
        with(h, "m9_frontiere", p -> {
            at("2026-12-09T05:59");
            check(claim(p) == DailyResult.OK, "avant 06:00");
            at("2026-12-09T06:00");
            check(claim(p) == DailyResult.OK, "après 06:00 : nouveau jour");
            at("2026-12-09T23:00");
            check(claim(p) == DailyResult.ALREADY_CLAIMED, "même jour");
            at("2026-12-08T12:00");
            check(claim(p) == DailyResult.CLOCK_BACK, "horloge reculée");
        });
    }

    @GameTest(template = EMPTY, batch = BATCH)
    public static void changingResetTimeDoesNotReopenClaim(GameTestHelper h) {
        with(h, "m9_reglage", p -> {
            at("2026-12-09T05:00");
            check(claim(p) == DailyResult.OK, "première réclamation");
            CodexConfig.DAILY_RESET_TIME.set("04:00");
            check(claim(p) == DailyResult.ALREADY_CLAIMED, "le changement d'heure ne rouvre pas");
            at("2026-12-09T06:00");
            check(claim(p) == DailyResult.OK, "au changement de jour prévu");
            CodexConfig.DAILY_RESET_TIME.set("06:00");
        });
    }

    @GameTest(template = EMPTY, batch = BATCH)
    public static void missedDayStepBack(GameTestHelper h) {
        with(h, "m9_manque", p -> {
            claimedAgo(p, 3, 16);
            check(claim(p) == DailyResult.OK && index(p) == 7, "recul d'un palier : " + index(p));
        });
    }

    @GameTest(template = EMPTY, batch = BATCH)
    public static void fullInventoryGoesToMail(GameTestHelper h) {
        with(h, "m9_plein", p -> {
            for (int i = 0; i < 36; i++) {
                p.getInventory().setItem(i, new ItemStack(Items.DIRT, 64));
            }
            claimedAgo(p, 1, 5);
            check(claim(p) == DailyResult.OK, "réclamation");
            check(MailService.get(p.server).inbox(p.getUUID()).stream().anyMatch(m -> m.kind() == MailKind.REWARD
                    && m.items().stream().anyMatch(s -> s.is(Items.EXPERIENCE_BOTTLE))), "courrier attendu");
        });
    }

    private static void authenticated(ServerPlayer p) {
        MinecraftForge.EVENT_BUS.post(new SceauAuthenticatedEvent(p, false, false, false));
    }

    @GameTest(template = EMPTY, batch = BATCH)
    public static void reminderOnlyWhenClaimable(GameTestHelper h) {
        with(h, "m9_rappel", p -> {
            received(p, "");
            authenticated(p);
            check(received(p, REMINDER) == 1, "rappel attendu");
            claim(p);
            received(p, "");
            authenticated(p);
            check(received(p, REMINDER) == 0, "pas de rappel après réclamation");
        });
    }

    private static BlockPos altar(GameTestHelper h) {
        h.setBlock(new BlockPos(1, 1, 1), CodexContent.AUTEL.get());
        return h.absolutePos(new BlockPos(1, 1, 1));
    }

    private static void near(ServerPlayer p, BlockPos pos, double offset) {
        p.teleportTo(pos.getX() + 0.5 + offset, pos.getY(), pos.getZ() + 0.5);
    }

    private static void pageClaim(ServerPlayer p) {
        WebActionRouter.dispatch(p, new C2SWebAction("daily", "claim", new JsonObject().toString()));
    }

    @GameTest(template = EMPTY, batch = BATCH)
    public static void altarClaimsOnceAndOpensScreen(GameTestHelper h) {
        with(h, "m9_autel", p -> {
            BlockPos pos = altar(h);
            near(p, pos, 1);
            click(p, pos);
            check(WebSessions.current(p).filter("daily"::equals).isPresent(), "écran ouvert");
            long before = balance(p);
            pageClaim(p);
            check(balance(p) == before + 100, "réclamé");
            pageClaim(p);
            check(balance(p) == before + 100, "pas deux fois");
        });
    }

    @GameTest(template = EMPTY, batch = BATCH)
    public static void claimFromAltarRequiresProximity(GameTestHelper h) {
        with(h, "m9_loin", p -> {
            BlockPos pos = altar(h);
            near(p, pos, 1);
            click(p, pos);
            near(p, pos, 20);
            long before = balance(p);
            pageClaim(p);
            check(balance(p) == before && claim(p) == DailyResult.OK, "refusé de loin, rien de consommé");
        });
    }

    @GameTest(template = EMPTY, batch = BATCH)
    public static void nonStaffCannotPlaceAltar(GameTestHelper h) {
        with(h, "m9_pose", p -> {
            BlockPos pos = h.absolutePos(new BlockPos(1, 1, 1));
            BlockPlaceContext ctx = new BlockPlaceContext(p.level(), p, InteractionHand.MAIN_HAND,
                    new ItemStack(CodexContent.AUTEL_ITEM.get()),
                    new BlockHitResult(Vec3.atCenterOf(pos), net.minecraft.core.Direction.UP, pos, false));
            check(CodexContent.AUTEL.get().getStateForPlacement(ctx) == null, "pose refusée");
            TestPlayers.op(p);
            check(CodexContent.AUTEL.get().getStateForPlacement(ctx) != null, "pose du staff");
        });
    }

    @GameTest(template = EMPTY, batch = BATCH)
    public static void disabledDailyIsInert(GameTestHelper h) {
        with(h, "m9_coupee", p -> {
            claimedAgo(p, 1, 0);
            DailyData.Entry before = DailyData.get(p.server).entry(p.getUUID());
            CodexConfig.DAILY_ENABLED.set(false);
            long money = balance(p);
            check(claim(p) == DailyResult.DISABLED && balance(p) == money, "réclamation refusée");
            BlockPos pos = altar(h);
            near(p, pos, 1);
            click(p, pos);
            check(WebSessions.current(p).filter("daily"::equals).isEmpty(), "pas d'écran");
            received(p, "");
            authenticated(p);
            check(received(p, REMINDER) == 0, "pas de rappel");
            check(DailyData.get(p.server).entry(p.getUUID()).equals(before), "données intactes");
            CodexConfig.DAILY_ENABLED.set(true);
            check(claim(p) == DailyResult.OK && index(p) == 1, "réactivé : jour suivant");
        });
    }
}
