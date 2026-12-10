package fr.eriniumgroup.skyzer.gametest.actionlog;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.actionlog.ActionRecord;
import fr.eriniumgroup.skyzer.actionlog.ActionType;
import fr.eriniumgroup.skyzer.gametest.TestPlayers;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;

import static fr.eriniumgroup.skyzer.gametest.actionlog.ActionLogTestSupport.need;

/** Cases d'un coffre simple : 0-26 le coffre, 27-53 l'inventaire, 54-62 la barre. */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ContainerTrackerGameTest {

    private static final BlockPos CHEST = new BlockPos(0, 2, 0);

    private ContainerTrackerGameTest() {}

    private static boolean has(List<ActionRecord> records, ActionType type, String item, int count, BlockPos at) {
        return ActionLogTestSupport.of(records, type).stream().anyMatch(r -> r.target().equals(item)
                && r.count() == count && r.x() == at.getX() && r.y() == at.getY() && r.z() == at.getZ());
    }

    @GameTest(template = "empty3x3x3", batch = "actionlog_coffrepille")
    public static void coffrePille(GameTestHelper h) {
        long since = System.currentTimeMillis();
        ServerPlayer p = ActionLogTestSupport.player(h, "LogPillage");
        BlockPos at = ActionLogTestSupport.chest(h, CHEST, new ItemStack(Items.IRON_INGOT, 20));
        p.getInventory().setItem(0, ItemStack.EMPTY);
        ActionLogTestSupport.use(p, at);
        // Tout prendre en main, reposer 8 lingots un à un, ranger les 12 restants, puis déposer 3 pierres.
        p.containerMenu.clicked(0, 0, ClickType.PICKUP, p);
        for (int i = 0; i < 8; i++) {
            p.containerMenu.clicked(0, 1, ClickType.PICKUP, p);
        }
        p.containerMenu.clicked(27, 0, ClickType.PICKUP, p);
        p.getInventory().setItem(0, new ItemStack(Items.STONE, 3));
        p.containerMenu.clicked(54, 0, ClickType.QUICK_MOVE, p);
        p.closeContainer();
        List<ActionRecord> records = ActionLogTestSupport.by(h, "LogPillage", since);
        need(h, ActionLogTestSupport.of(records, ActionType.CONTAINER_OPEN).size() == 1, "ouverture absente : " + records);
        need(h, has(records, ActionType.ITEM_TAKE, "minecraft:iron_ingot", 12, at), "prise absente : " + records);
        need(h, has(records, ActionType.ITEM_PUT, "minecraft:stone", 3, at), "dépôt absent : " + records);
        TestPlayers.leave(p);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "actionlog_deconnexion")
    public static void deconnexionMenuOuvert(GameTestHelper h) {
        long since = System.currentTimeMillis();
        ServerPlayer p = ActionLogTestSupport.player(h, "LogDeco");
        BlockPos at = ActionLogTestSupport.chest(h, CHEST, new ItemStack(Items.IRON_INGOT, 5));
        ActionLogTestSupport.use(p, at);
        p.containerMenu.clicked(0, 0, ClickType.QUICK_MOVE, p);
        TestPlayers.leave(p);
        List<ActionRecord> records = ActionLogTestSupport.by(h, "LogDeco", since);
        need(h, has(records, ActionType.ITEM_TAKE, "minecraft:iron_ingot", 5, at), "prise perdue : " + records);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "actionlog_menusansbloc")
    public static void menuSansBlocIgnore(GameTestHelper h) {
        long since = System.currentTimeMillis();
        ServerPlayer p = ActionLogTestSupport.player(h, "LogSac");
        SimpleContainer bag = new SimpleContainer(27);
        bag.setItem(0, new ItemStack(Items.IRON_INGOT, 5));
        p.openMenu(new SimpleMenuProvider((id, inv, pl) -> ChestMenu.threeRows(id, inv, bag), Component.literal("sac")));
        p.containerMenu.clicked(0, 0, ClickType.QUICK_MOVE, p);
        p.closeContainer();
        List<ActionRecord> records = ActionLogTestSupport.by(h, "LogSac", since);
        need(h, records.isEmpty(), "menu sans bloc journalisé : " + records);
        TestPlayers.leave(p);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "actionlog_partage")
    public static void conteneurPartageNAccusePasLeSpectateur(GameTestHelper h) {
        long since = System.currentTimeMillis();
        ServerPlayer thief = ActionLogTestSupport.player(h, "LogVoleur");
        ServerPlayer witness = ActionLogTestSupport.player(h, "LogTemoin");
        BlockPos at = ActionLogTestSupport.chest(h, CHEST, new ItemStack(Items.IRON_INGOT, 5));
        ActionLogTestSupport.use(thief, at);
        ActionLogTestSupport.use(witness, at);
        thief.containerMenu.clicked(0, 0, ClickType.QUICK_MOVE, thief);
        // Le témoin ferme le premier : sa différence verrait le vide laissé par l'autre.
        witness.closeContainer();
        thief.closeContainer();
        need(h, has(ActionLogTestSupport.by(h, "LogVoleur", since), ActionType.ITEM_TAKE, "minecraft:iron_ingot", 5, at),
                "prise du voleur absente");
        List<ActionRecord> seen = ActionLogTestSupport.by(h, "LogTemoin", since);
        need(h, ActionLogTestSupport.of(seen, ActionType.ITEM_TAKE).isEmpty(), "témoin accusé : " + seen);
        TestPlayers.leave(thief);
        TestPlayers.leave(witness);
        h.succeed();
    }
}
