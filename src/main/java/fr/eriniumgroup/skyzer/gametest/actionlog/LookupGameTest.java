package fr.eriniumgroup.skyzer.gametest.actionlog;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.actionlog.ActionRecord;
import fr.eriniumgroup.skyzer.actionlog.ActionType;
import fr.eriniumgroup.skyzer.gametest.TestPlayers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

import static fr.eriniumgroup.skyzer.gametest.actionlog.ActionLogTestSupport.need;

/**
 * La réponse d'une recherche revient plus tard : on attend par {@code succeedWhen} avec un large délai, le serveur de
 * GameTests ne bridant pas ses ticks.
 */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class LookupGameTest {

    private static final BlockPos AT = new BlockPos(0, 2, 0);

    private LookupGameTest() {}

    private static ServerPlayer staff(GameTestHelper h, String name) {
        ServerPlayer s = ActionLogTestSupport.player(h, name);
        TestPlayers.op(s);
        return s;
    }

    private static void command(ServerPlayer p, String command) {
        p.server.getCommands().performPrefixedCommand(p.createCommandSourceStack(), command);
    }

    private static BlockPos placeStone(GameTestHelper h, ServerPlayer p) {
        h.setBlock(AT.below(), Blocks.DIRT);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STONE, 4));
        ActionLogTestSupport.use(p, h.absolutePos(AT.below()));
        return h.absolutePos(AT);
    }

    /** Attend qu'un message remplisse la condition, en gardant ceux déjà lus. */
    private static void await(GameTestHelper h, ServerPlayer reader, Predicate<String> wanted, Runnable then) {
        List<String> seen = new ArrayList<>();
        h.succeedWhen(() -> {
            for (Component c : TestPlayers.systemMessages(reader)) {
                seen.add(ActionLogTestSupport.flat(c));
            }
            if (seen.stream().noneMatch(wanted)) {
                throw new GameTestAssertException("message attendu absent : " + seen);
            }
            then.run();
        });
    }

    @GameTest(template = "empty3x3x3", batch = "actionlog_inspectgauche", timeoutTicks = 20000)
    public static void inspectClicGaucheNeCassePas(GameTestHelper h) {
        ServerPlayer builder = ActionLogTestSupport.player(h, "LogBatisseur");
        BlockPos at = placeStone(h, builder);
        ServerPlayer s = staff(h, "LogInspecteur");
        command(s, "skz inspect");
        s.gameMode.handleBlockBreakAction(at, ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK, Direction.UP,
                h.getLevel().getMaxBuildHeight(), 1);
        s.gameMode.destroyBlock(at);
        need(h, h.getBlockState(AT).is(Blocks.STONE), "bloc cassé en mode inspection");
        TestPlayers.systemMessages(builder);
        await(h, s, m -> m.contains("actionlog.line.place") && m.contains("LogBatisseur"), () -> {
            command(s, "skz inspect");
            TestPlayers.leave(s);
            TestPlayers.leave(builder);
        });
    }

    @GameTest(template = "empty3x3x3", batch = "actionlog_inspectcoffre", timeoutTicks = 20000)
    public static void inspectCoffre(GameTestHelper h) {
        ServerPlayer thief = ActionLogTestSupport.player(h, "LogSteve");
        BlockPos at = ActionLogTestSupport.chest(h, AT, new ItemStack(Items.IRON_INGOT, 12));
        ActionLogTestSupport.use(thief, at);
        thief.containerMenu.clicked(0, 0, ClickType.QUICK_MOVE, thief);
        thief.closeContainer();
        ServerPlayer s = staff(h, "LogEnqueteur");
        command(s, "skz inspect");
        ActionLogTestSupport.use(s, at);
        need(h, s.containerMenu == s.inventoryMenu, "coffre ouvert en mode inspection");
        await(h, s, m -> m.contains("actionlog.line.take") && m.contains("LogSteve") && m.contains(";12;")
                && m.contains("item.minecraft.iron_ingot") && m.contains("format.duration"), () -> {
            command(s, "skz inspect");
            TestPlayers.leave(s);
            TestPlayers.leave(thief);
        });
    }

    @GameTest(template = "empty3x3x3", batch = "actionlog_lookupjoueur", timeoutTicks = 20000)
    public static void lookupParJoueur(GameTestHelper h) {
        ServerPlayer builder = ActionLogTestSupport.player(h, "LogCherche");
        placeStone(h, builder);
        ServerPlayer s = staff(h, "LogLecteur");
        command(s, "skz lookup u:logcherche t:1h a:place");
        await(h, s, m -> m.contains("actionlog.line.place") && m.contains("LogCherche"), () -> {
            TestPlayers.leave(s);
            TestPlayers.leave(builder);
        });
    }

    @GameTest(template = "empty3x3x3", batch = "actionlog_recherchelarge", timeoutTicks = 100000)
    public static void rechercheLargeHorsTick(GameTestHelper h) {
        ServerPlayer s = staff(h, "LogLarge");
        long now = System.currentTimeMillis();
        for (int i = 0; i < 10_000; i++) {
            ActionLogTestSupport.log(h).record(Level.OVERWORLD, new ActionRecord(now, ActionType.BLOCK_BREAK,
                    200_000 + i % 2000, 64, 200_000, null, "LogFoule", "minecraft:stone", 1, ""));
        }
        TestPlayers.systemMessages(s);
        command(s, "skz lookup a:break t:30d");
        need(h, TestPlayers.systemMessages(s).isEmpty(), "résultat rendu dans le tick de la commande");
        // Plafonné à maxResults (1000 par défaut).
        await(h, s, m -> m.startsWith("skyzer_beyond.actionlog.page(") && m.contains(";1000;"),
                () -> TestPlayers.leave(s));
    }

    @GameTest(template = "empty3x3x3", batch = "actionlog_inspectseau")
    public static void inspectSeauNeVersePas(GameTestHelper h) {
        ActionLogTestSupport.clear(h);
        h.setBlock(new BlockPos(1, 1, 1), Blocks.STONE);
        ServerPlayer s = staff(h, "LogInspecteurSeau");
        command(s, "skz inspect");
        ActionLogTestSupport.lookDown(h, s);
        s.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.LAVA_BUCKET));
        ActionLogTestSupport.useItem(s);
        BlockPos at = h.absolutePos(new BlockPos(1, 2, 1));
        boolean poured = !h.getLevel().getBlockState(at).isAir();
        h.setBlock(new BlockPos(1, 2, 1), Blocks.AIR);
        command(s, "skz inspect");
        TestPlayers.leave(s);
        ActionLogTestSupport.clear(h);
        ActionLogTestSupport.need(h, !poured, "seau vidé en mode inspection");
        h.succeed();
    }
}
