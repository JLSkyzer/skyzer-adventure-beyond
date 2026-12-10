package fr.eriniumgroup.skyzer.gametest.actionlog;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.actionlog.ActionLogService;
import fr.eriniumgroup.skyzer.actionlog.ActionRecord;
import fr.eriniumgroup.skyzer.actionlog.ActionType;
import fr.eriniumgroup.skyzer.actionlog.store.StoreQuery;
import fr.eriniumgroup.skyzer.gametest.TestPlayers;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static fr.eriniumgroup.skyzer.gametest.actionlog.ActionLogTestSupport.need;

/**
 * Charge (§6.3, critère de coût) : 20 joueurs réels pendant 2 400 ticks. Hypothèse de charge, volontairement au-dessus
 * d'un joueur actif ordinaire : une pose et un cassage toutes les 10 ticks, un coffre ouvert avec 3 piles déplacées
 * toutes les 100 ticks, une explosion toutes les 600 ticks. On mesure le temps passé par le journal sur le fil du
 * serveur, pas le TPS (le serveur de GameTests ne bride pas ses ticks).
 */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ActionLogLoadGameTest {

    private static final int PLAYERS = 20;
    private static final int DURATION = 2400;
    private static final int FLOOR = 30;

    private ActionLogLoadGameTest() {}

    @GameTest(template = "empty3x3x3", batch = "actionlog_load", timeoutTicks = 3000)
    public static void vingtJoueursSousUneDemiMilliseconde(GameTestHelper h) {
        long since = System.currentTimeMillis();
        ActionLogService log = ActionLogTestSupport.log(h);
        for (int x = 0; x < 48; x++) {
            for (int z = 0; z < 48; z++) {
                h.setBlock(new BlockPos(x, FLOOR, z), Blocks.OBSIDIAN);
                // La structure peut être générée dans la roche : sans ce vidage, la première pose échoue.
                for (int y = 1; y <= 3; y++) {
                    h.setBlock(new BlockPos(x, FLOOR + y, z), Blocks.AIR);
                }
            }
        }
        List<ServerPlayer> players = new ArrayList<>();
        List<BlockPos> chests = new ArrayList<>();
        List<BlockPos> spots = new ArrayList<>();
        for (int i = 0; i < PLAYERS; i++) {
            BlockPos base = new BlockPos(4 + 8 * (i % 5), FLOOR + 1, 4 + 8 * (i / 5));
            h.setBlock(base.south(2), Blocks.CHEST);
            ChestBlockEntity chest = (ChestBlockEntity) h.getBlockEntity(base.south(2));
            for (int slot = 0; slot < chest.getContainerSize(); slot++) {
                chest.setItem(slot, new ItemStack(Items.IRON_INGOT, 64));
            }
            ServerPlayer p = TestPlayers.join(h, "Charge" + i);
            p.setGameMode(GameType.CREATIVE);
            BlockPos stand = h.absolutePos(base);
            p.teleportTo(h.getLevel(), stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5, 0, 0);
            players.add(p);
            chests.add(h.absolutePos(base.south(2)));
            spots.add(h.absolutePos(base.east(2)));
        }
        long sizeBefore = log.store().sizeOnDisk();
        long writtenBefore = log.writer().written();
        List<String> missed = new ArrayList<>();
        int[] tick = {0};
        int[] visits = new int[PLAYERS];
        h.onEachTick(() -> {
            int t = tick[0]++;
            if (t < DURATION) {
                for (int i = 0; i < PLAYERS; i++) {
                    ServerPlayer p = players.get(i);
                    if ((t + i) % 10 == 0) {
                        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STONE, 64));
                        ActionLogTestSupport.use(p, spots.get(i).below());
                        if (!h.getLevel().getBlockState(spots.get(i)).is(Blocks.STONE) && missed.size() < 5) {
                            missed.add("t=" + t + " joueur=" + i + " " + h.getLevel().getBlockState(spots.get(i)));
                        }
                        p.gameMode.destroyBlock(spots.get(i));
                    }
                    if ((t + i * 5) % 100 == 0) {
                        visit(p, chests.get(i), visits[i]++ % 2 == 0);
                    }
                }
                if (t % 600 == 300) {
                    explode(h, players.get(0));
                }
            } else if (t == DURATION + 20) {
                need(h, missed.isEmpty(), "poses refusées par le jeu : " + missed);
                finish(h, log, players, since, sizeBefore, writtenBefore);
            }
        });
    }

    /** Ouvre, déplace trois piles (prise ou retour), ferme. */
    private static void visit(ServerPlayer p, BlockPos chest, boolean take) {
        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        ActionLogTestSupport.use(p, chest);
        if (take) {
            for (int slot = 0; slot < 3; slot++) {
                p.containerMenu.clicked(slot, 0, ClickType.QUICK_MOVE, p);
            }
        } else {
            int moved = 0;
            for (int slot = 27; slot < p.containerMenu.slots.size() && moved < 3; slot++) {
                if (p.containerMenu.getSlot(slot).getItem().is(Items.IRON_INGOT)) {
                    p.containerMenu.clicked(slot, 0, ClickType.QUICK_MOVE, p);
                    moved++;
                }
            }
        }
        p.closeContainer();
    }

    private static void explode(GameTestHelper h, ServerPlayer owner) {
        for (int x = 42; x < 47; x++) {
            for (int y = 1; y <= 2; y++) {
                for (int z = 42; z < 47; z++) {
                    h.setBlock(new BlockPos(x, FLOOR + y, z), Blocks.DIRT);
                }
            }
        }
        BlockPos at = h.absolutePos(new BlockPos(44, FLOOR + 3, 44));
        PrimedTnt tnt = new PrimedTnt(h.getLevel(), at.getX() + 0.5, at.getY(), at.getZ() + 0.5, owner);
        tnt.setFuse(2);
        h.getLevel().addFreshEntity(tnt);
    }

    private static void finish(GameTestHelper h, ActionLogService log, List<ServerPlayer> players, long since,
                               long sizeBefore, long writtenBefore) {
        double avg = log.metrics().avgMsPerTick();
        double max = log.metrics().maxMsPerTick();
        log.writer().flush();
        List<ActionRecord> mine;
        try {
            mine = log.store().read(new StoreQuery(null, since, System.currentTimeMillis() + 60_000, null,
                    r -> r.actor().startsWith("Charge")), 100_000);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        long bytes = log.store().sizeOnDisk() - sizeBefore;
        long records = log.writer().written() - writtenBefore;
        SkyzerBeyond.LOGGER.info(String.format(Locale.ROOT,
                "ACTIONLOG_LOAD avg=%.4f ms max=%.4f ms events=%d records=%d bytes=%d bytesPerRecord=%.1f",
                avg, max, log.metrics().events(), records, bytes, records == 0 ? 0 : (double) bytes / records));
        players.forEach(TestPlayers::leave);
        for (int x = 0; x < 48; x++) {
            for (int y = 0; y <= 3; y++) {
                for (int z = 0; z < 48; z++) {
                    h.setBlock(new BlockPos(x, FLOOR + y, z), Blocks.AIR);
                }
            }
        }
        expect(h, mine, ActionType.BLOCK_PLACE, PLAYERS * 240);
        expect(h, mine, ActionType.BLOCK_BREAK, PLAYERS * 240);
        expect(h, mine, ActionType.CONTAINER_OPEN, PLAYERS * 24);
        long moves = mine.stream().filter(r -> r.type() == ActionType.ITEM_TAKE || r.type() == ActionType.ITEM_PUT).count();
        need(h, moves == PLAYERS * 24, "prises et dépôts : " + moves);
        need(h, mine.stream().anyMatch(r -> r.type() == ActionType.EXPLOSION), "aucune explosion journalisée");
        need(h, avg < 0.5, "coût moyen : " + avg + " ms/tick");
        h.succeed();
    }

    private static void expect(GameTestHelper h, List<ActionRecord> records, ActionType type, int expected) {
        int found = ActionLogTestSupport.of(records, type).size();
        need(h, found == expected, type + " : " + found + " au lieu de " + expected);
    }
}
