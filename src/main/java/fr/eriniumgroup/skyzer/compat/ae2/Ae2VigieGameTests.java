package fr.eriniumgroup.skyzer.compat.ae2;

import appeng.api.config.Actionable;
import appeng.api.networking.IGrid;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.storage.MEStorage;
import appeng.blockentity.storage.ChestBlockEntity;
import appeng.me.helpers.IGridConnectedBlockEntity;
import com.mojang.authlib.GameProfile;
import fr.eriniumgroup.skyzer.vigie.VigieBlockEntity;
import fr.eriniumgroup.skyzer.vigie.VigieContent;
import fr.eriniumgroup.skyzer.vigie.logic.Combinator;
import fr.eriniumgroup.skyzer.vigie.logic.Comparison;
import fr.eriniumgroup.skyzer.vigie.logic.Condition;
import fr.eriniumgroup.skyzer.vigie.logic.OutputMode;
import fr.eriniumgroup.skyzer.vigie.logic.VigieSettings;
import fr.eriniumgroup.skyzer.vigie.logic.WatchedItem;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Vigie sur un vrai réseau AE2 ad hoc : cellule d'énergie créative, ME Chest avec une cellule 1k, Vigie. Enregistrés
 * par {@code Ae2Vigie}, donc seulement avec AE2.
 */
@PrefixGameTestTemplate(false)
public final class Ae2VigieGameTests {

    private static final String NS = "skyzer_beyond";
    private static final String TEMPLATE = "empty3x3x3";

    private static final BlockPos ENERGY = new BlockPos(0, 1, 1);
    private static final BlockPos CHEST = new BlockPos(1, 1, 1);
    private static final BlockPos WATCHER = new BlockPos(2, 1, 1);

    private Ae2VigieGameTests() {}

    private static final UUID OWNER = UUID.nameUUIDFromBytes("vigie_proprietaire".getBytes());
    private static final UUID STRANGER = UUID.nameUUIDFromBytes("vigie_etranger".getBytes());

    private static FakePlayer player(GameTestHelper h, UUID id, String name) {
        return FakePlayerFactory.get(h.getLevel(), new GameProfile(id, name));
    }

    private static void own(GameTestHelper h, BlockPos pos, UUID owner) {
        ((IGridConnectedBlockEntity) h.getBlockEntity(pos)).getMainNode().setOwningPlayer(player(h, owner, "skz_ae2"));
    }

    private static VigieBlockEntity build(GameTestHelper h, boolean powered) {
        return build(h, powered, OWNER);
    }

    /** {@code networkOwner} pose l'énergie et le ME Chest ; la Vigie est à {@link #OWNER}. */
    private static VigieBlockEntity build(GameTestHelper h, boolean powered, UUID networkOwner) {
        if (powered) {
            h.setBlock(ENERGY, ForgeRegistries.BLOCKS.getValue(new ResourceLocation("ae2", "creative_energy_cell")));
        }
        h.setBlock(CHEST, ForgeRegistries.BLOCKS.getValue(new ResourceLocation("ae2", "chest")));
        ((ChestBlockEntity) h.getBlockEntity(CHEST)).setCell(
                new ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation("ae2", "item_storage_cell_1k"))));
        if (powered) {
            own(h, ENERGY, networkOwner);
        }
        own(h, CHEST, networkOwner);
        h.setBlock(WATCHER, VigieContent.STOCK_WATCHER.get());
        VigieBlockEntity be = (VigieBlockEntity) h.getBlockEntity(WATCHER);
        be.setOwner(player(h, OWNER, "skz_vigie"));
        return be;
    }

    private static Ae2GridLink link(VigieBlockEntity be) {
        return (Ae2GridLink) be.link();
    }

    private static MEStorage storage(GameTestHelper h, VigieBlockEntity be) {
        Ae2GridLink link = link(be);
        IGrid grid = link == null ? null : link.grid();
        if (grid == null || !link.node().isActive()) {
            h.fail("réseau pas encore actif");
        }
        return grid.getStorageService().getInventory();
    }

    private static CompoundTag mark() {
        CompoundTag t = new CompoundTag();
        t.putInt("skz", 1);
        return t;
    }

    private static WatchedItem iron(boolean strict) {
        return new WatchedItem(new ResourceLocation("iron_ingot"), Optional.empty(), strict);
    }

    @GameTest(templateNamespace = NS, template = TEMPLATE, batch = "vigie_ae2_reseau", timeoutTicks = 300)
    public static void vigieSurReseauReel(GameTestHelper h) {
        VigieBlockEntity be = build(h, true);
        WatchedItem gold = new WatchedItem(new ResourceLocation("gold_ingot"), Optional.empty(), false);
        be.applySettings(new VigieSettings(
                List.of(new Condition(iron(false), Comparison.GT, 1000), new Condition(gold, Comparison.LT, 64)),
                Combinator.AND, OutputMode.BINARY, Optional.empty(), 0, 1000, 20));
        h.startSequence()
                .thenWaitUntil(() -> storage(h, be))
                .thenExecute(() -> {
                    storage(h, be).insert(AEItemKey.of(Items.IRON_INGOT), 1500, Actionable.MODULATE, IActionSource.empty());
                    storage(h, be).insert(AEItemKey.of(Items.GOLD_INGOT), 10, Actionable.MODULATE, IActionSource.empty());
                })
                .thenWaitUntil(() -> {
                    if (be.signal() != 15) {
                        h.fail("signal " + be.signal());
                    }
                })
                .thenExecute(() -> storage(h, be).extract(AEItemKey.of(Items.IRON_INGOT), 600, Actionable.MODULATE,
                        IActionSource.empty()))
                .thenWaitUntil(() -> {
                    if (be.signal() != 0) {
                        h.fail("signal " + be.signal());
                    }
                })
                .thenSucceed();
    }

    @GameTest(templateNamespace = NS, template = TEMPLATE, batch = "vigie_ae2_nbt", timeoutTicks = 300)
    public static void variantesNbtCompteesSelonLaCorrespondance(GameTestHelper h) {
        VigieBlockEntity be = build(h, true);
        h.startSequence()
                .thenWaitUntil(() -> storage(h, be))
                .thenExecute(() -> {
                    MEStorage s = storage(h, be);
                    s.insert(AEItemKey.of(Items.IRON_INGOT), 10, Actionable.MODULATE, IActionSource.empty());
                    s.insert(AEItemKey.of(Items.IRON_INGOT, mark()), 5, Actionable.MODULATE, IActionSource.empty());
                    // objet endommageable : toutes les usures comptent en « toutes variantes »
                    ItemStack worn = new ItemStack(Items.IRON_SWORD);
                    worn.setDamageValue(30);
                    s.insert(AEItemKey.of(new ItemStack(Items.IRON_SWORD)), 1, Actionable.MODULATE, IActionSource.empty());
                    s.insert(AEItemKey.of(worn), 1, Actionable.MODULATE, IActionSource.empty());
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    long all = be.stockSource().count(iron(false));
                    long plain = be.stockSource().count(iron(true));
                    long marked = be.stockSource().count(
                            new WatchedItem(new ResourceLocation("iron_ingot"), Optional.of(mark()), true));
                    long swords = be.stockSource().count(
                            new WatchedItem(new ResourceLocation("iron_sword"), Optional.empty(), false));
                    if (all != 15 || plain != 10 || marked != 5 || swords != 2) {
                        h.fail("toutes " + all + ", sans NBT " + plain + ", marquées " + marked + ", épées " + swords);
                    }
                })
                .thenSucceed();
    }

    @GameTest(templateNamespace = NS, template = TEMPLATE, batch = "vigie_ae2_etranger", timeoutTicks = 200)
    public static void leReseauDUnAutreNEstPasLu(GameTestHelper h) {
        VigieBlockEntity be = build(h, true, STRANGER);
        be.applySettings(new VigieSettings(List.of(new Condition(iron(false), Comparison.GE, 0)),
                Combinator.AND, OutputMode.BINARY, Optional.empty(), 0, 1000, 20));
        h.runAfterDelay(100, () -> {
            if (!be.stockSource().foreign() || be.online() || be.signal() != 0) {
                h.fail("réseau étranger lu : en ligne " + be.online() + ", signal " + be.signal());
            }
            h.succeed();
        });
    }

    @GameTest(templateNamespace = NS, template = TEMPLATE, batch = "vigie_ae2_sans_energie", timeoutTicks = 200)
    public static void sansEnergieHorsLigne(GameTestHelper h) {
        VigieBlockEntity be = build(h, false);
        be.applySettings(new VigieSettings(List.of(new Condition(iron(false), Comparison.GE, 0)),
                Combinator.AND, OutputMode.BINARY, Optional.empty(), 0, 1000, 20));
        h.runAfterDelay(100, () -> {
            if (be.online() || be.signal() != 0) {
                h.fail("sans énergie : en ligne " + be.online() + ", signal " + be.signal());
            }
            h.succeed();
        });
    }
}
