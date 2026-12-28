package fr.eriniumgroup.skyzer.gametest.actionlog;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.actionlog.ActionRecord;
import fr.eriniumgroup.skyzer.actionlog.ActionType;
import fr.eriniumgroup.skyzer.gametest.TestPlayers;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundContainerButtonClickPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.LecternMenu;
import net.minecraft.world.inventory.RecipeBookMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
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
        // la connexion est notée elle aussi : seuls les objets comptent ici
        List<ActionRecord> records = ActionLogTestSupport.by(h, "LogSac", since).stream().filter(r -> r.type() != ActionType.LOGIN).toList();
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

    private static boolean moved(List<ActionRecord> records) {
        return !ActionLogTestSupport.of(records, ActionType.ITEM_TAKE).isEmpty()
                || !ActionLogTestSupport.of(records, ActionType.ITEM_PUT).isEmpty();
    }

    @GameTest(template = "empty3x3x3", batch = "actionlog_entonnoir", timeoutTicks = 200)
    public static void entonnoirNonImputeAuSpectateur(GameTestHelper h) {
        long since = System.currentTimeMillis();
        ActionLogTestSupport.clear(h);
        h.setBlock(new BlockPos(0, 2, 0), Blocks.HOPPER);
        BlockPos top = new BlockPos(0, 3, 0);
        BlockPos at = ActionLogTestSupport.chest(h, top, new ItemStack(Items.IRON_INGOT, 20));
        ServerPlayer p = ActionLogTestSupport.player(h, "LogRegarde");
        ActionLogTestSupport.use(p, at);
        h.runAfterDelay(40, () -> {
            need(h, p.containerMenu != p.inventoryMenu, "le coffre n'est plus regardé");
            need(h, ((ChestBlockEntity) h.getBlockEntity(top)).getItem(0).getCount() < 20, "l'entonnoir n'a rien pris");
            p.closeContainer();
            List<ActionRecord> records = ActionLogTestSupport.by(h, "LogRegarde", since);
            need(h, !moved(records), "l'entonnoir est imputé au spectateur : " + records);
            TestPlayers.leave(p);
            ActionLogTestSupport.clear(h);
            h.succeed();
        });
    }

    @GameTest(template = "empty3x3x3", batch = "actionlog_coffrecasse")
    public static void coffreCasseNonImputeAuSpectateur(GameTestHelper h) {
        long since = System.currentTimeMillis();
        ActionLogTestSupport.clear(h);
        BlockPos at = ActionLogTestSupport.chest(h, CHEST, new ItemStack(Items.IRON_INGOT, 20));
        ServerPlayer watcher = ActionLogTestSupport.player(h, "LogBadaud");
        ServerPlayer breaker = ActionLogTestSupport.player(h, "LogCasseur");
        ActionLogTestSupport.use(watcher, at);
        need(h, watcher.containerMenu != watcher.inventoryMenu, "coffre non ouvert");
        need(h, breaker.gameMode.destroyBlock(at), "coffre non cassé");
        watcher.closeContainer();
        List<ActionRecord> records = ActionLogTestSupport.by(h, "LogBadaud", since);
        need(h, !moved(records), "la casse est imputée au spectateur : " + records);
        TestPlayers.leave(watcher);
        TestPlayers.leave(breaker);
        ActionLogTestSupport.sweep(h);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "actionlog_enchantement")
    public static void tableDEnchantementADeux(GameTestHelper h) {
        long since = System.currentTimeMillis();
        ActionLogTestSupport.clear(h);
        h.setBlock(CHEST, Blocks.ENCHANTING_TABLE);
        BlockPos at = h.absolutePos(CHEST);
        ServerPlayer user = ActionLogTestSupport.player(h, "LogEnchanteur");
        ServerPlayer other = ActionLogTestSupport.player(h, "LogVoisin");
        user.getInventory().setItem(0, new ItemStack(Items.LAPIS_LAZULI, 3));
        ActionLogTestSupport.use(user, at);
        ActionLogTestSupport.use(other, at);
        // Cases de la table : 0 objet, 1 lapis, 2-28 inventaire, 29-37 barre.
        user.containerMenu.clicked(29, 0, ClickType.QUICK_MOVE, user);
        need(h, user.containerMenu.getSlot(1).getItem().getCount() == 3, "lapis non posé");
        other.closeContainer();
        // La table rend le lapis en se fermant : ni dépôt ni prise.
        user.closeContainer();
        need(h, user.getInventory().countItem(Items.LAPIS_LAZULI) == 3, "lapis non rendu");
        List<ActionRecord> seen = ActionLogTestSupport.by(h, "LogVoisin", since);
        need(h, !moved(seen), "vol inventé chez le voisin : " + seen);
        List<ActionRecord> mine = ActionLogTestSupport.by(h, "LogEnchanteur", since);
        need(h, !moved(mine), "objet rendu journalisé : " + mine);
        TestPlayers.leave(user);
        TestPlayers.leave(other);
        ActionLogTestSupport.clear(h);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "actionlog_pupitre")
    public static void livrePrisAuPupitreParBouton(GameTestHelper h) {
        long since = System.currentTimeMillis();
        ActionLogTestSupport.clear(h);
        h.setBlock(CHEST, Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.HAS_BOOK, true));
        ((LecternBlockEntity) h.getBlockEntity(CHEST)).setBook(new ItemStack(Items.WRITTEN_BOOK));
        BlockPos at = h.absolutePos(CHEST);
        ServerPlayer p = ActionLogTestSupport.player(h, "LogLecteurPupitre");
        ActionLogTestSupport.use(p, at);
        p.connection.handleContainerButtonClick(new ServerboundContainerButtonClickPacket(p.containerMenu.containerId,
                LecternMenu.BUTTON_TAKE_BOOK));
        p.closeContainer();
        List<ActionRecord> records = ActionLogTestSupport.by(h, "LogLecteurPupitre", since);
        need(h, has(records, ActionType.ITEM_TAKE, "minecraft:written_book", 1, at), "livre pris non journalisé : " + records);
        TestPlayers.leave(p);
        ActionLogTestSupport.clear(h);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "actionlog_livrerecettes")
    public static void depotParLeLivreDeRecettes(GameTestHelper h) {
        long since = System.currentTimeMillis();
        ActionLogTestSupport.clear(h);
        h.setBlock(CHEST, Blocks.FURNACE);
        BlockPos at = h.absolutePos(CHEST);
        ServerPlayer p = ActionLogTestSupport.player(h, "LogCuisinier");
        p.getInventory().setItem(0, new ItemStack(Items.RAW_IRON, 4));
        Recipe<?> recipe = h.getLevel().getRecipeManager()
                .byKey(new ResourceLocation("minecraft", "iron_ingot_from_smelting_raw_iron")).orElseThrow();
        p.awardRecipes(List.of(recipe));
        ActionLogTestSupport.use(p, at);
        ((RecipeBookMenu<?>) p.containerMenu).handlePlacement(false, recipe, p);
        int placed = p.containerMenu.getSlot(0).getItem().getCount();
        need(h, placed > 0, "le livre de recettes n'a rien posé");
        p.closeContainer();
        List<ActionRecord> records = ActionLogTestSupport.by(h, "LogCuisinier", since);
        need(h, has(records, ActionType.ITEM_PUT, "minecraft:raw_iron", placed, at), "dépôt non journalisé : " + records);
        TestPlayers.leave(p);
        ActionLogTestSupport.clear(h);
        ActionLogTestSupport.sweep(h);
        h.succeed();
    }
}
