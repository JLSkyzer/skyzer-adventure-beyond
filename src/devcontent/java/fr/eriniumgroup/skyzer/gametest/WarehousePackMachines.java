package fr.eriniumgroup.skyzer.gametest;

import fr.eriniumgroup.skyzer.warehouse.WarehouseContent;
import fr.eriniumgroup.skyzer.warehouse.WarehouseService;
import fr.eriniumgroup.skyzer.warehouse.craft.CouplerBlock;
import fr.eriniumgroup.skyzer.warehouse.craft.CouplerBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.craft.OutputBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.net.Bins;
import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

import static fr.eriniumgroup.skyzer.gametest.WarehouseCraftGameTests.A;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.MIDDLE;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.be;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.facing;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.lane;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.need;
import static fr.eriniumgroup.skyzer.gametest.WarehouseGameTests.svc;

/** Critère 83 : le Coupleur avec les vraies machines du pack. Lancer : {@code /skzpacktests warehouse_pack}. */
@net.minecraftforge.gametest.PrefixGameTestTemplate(false)
public final class WarehousePackMachines {

    private static final BlockPos OUT = A.east();

    private WarehousePackMachines() {}

    @GameTest(templateNamespace = "skyzer_beyond", template = "empty11x3x5", batch = "warehouse_pack_mekanism", timeoutTicks = 9000)
    public static void warehouse_pack_mekanism_crusher(GameTestHelper h) throws ReflectiveOperationException {
        lane(h);
        Block crusher = ForgeRegistries.BLOCKS.getValue(new ResourceLocation("mekanism:crusher"));
        need(h, crusher != null && crusher != Blocks.AIR, "Mekanism absent");
        CouplerBlockEntity c = WarehouseCraftGameTests.coupler(h, crusher);
        run(h, c, "mekanism:crusher", "mekanism:crushing", "wh_mekanism", List.of(A.south()));
    }

    /** Le concasseur ne laisse rien prendre : il pousse son résultat devant lui, dans un second Coupleur. */
    @GameTest(templateNamespace = "skyzer_beyond", template = "empty11x3x5", batch = "warehouse_pack_ie", timeoutTicks = 9000)
    public static void warehouse_pack_immersive_crusher(GameTestHelper h) throws ReflectiveOperationException {
        lane(h);
        BlockPos from = new BlockPos(5, -1, 4);
        for (BlockPos p : BlockPos.betweenClosed(from.offset(-1, 0, 0), from.offset(5, 3, 4))) {
            h.setBlock(p, Blocks.AIR);
        }
        Class<?> handler = Class.forName("blusunrize.immersiveengineering.api.multiblocks.MultiblockHandler"),
                kind = Class.forName("blusunrize.immersiveengineering.api.multiblocks.MultiblockHandler$IMultiblock");
        Object shape = handler.getMethod("getByUniqueName", ResourceLocation.class).invoke(null, new ResourceLocation("immersiveengineering:multiblocks/crusher"));
        need(h, shape != null, "concasseur inconnu");
        for (Object o : (List<?>) kind.getMethod("getStructure", Level.class).invoke(shape, h.getLevel())) {
            StructureTemplate.StructureBlockInfo b = (StructureTemplate.StructureBlockInfo) o;
            h.setBlock(from.offset(b.pos()), b.state());
        }
        BlockPos trigger = h.absolutePos(from.offset((BlockPos) kind.getMethod("getTriggerOffset").invoke(shape)));
        ServerPlayer mason = TestPlayers.join(h, "wh_macon");
        boolean made = false;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            made = made || (boolean) kind.getMethod("createStructure", Level.class, BlockPos.class, Direction.class, Player.class).invoke(shape, h.getLevel(), trigger, d, mason);
        }
        TestPlayers.leave(mason);
        need(h, made, "le concasseur ne s'assemble pas");
        // la sortie est au sud, en bas au milieu ; un câble fait le tour de la machine
        BlockPos mouth = from.offset(2, 0, 3);
        for (int z = 3; z <= 7; z++) {
            h.setBlock(new BlockPos(10, 1, z), WarehouseContent.CABLE.get());
        }
        h.setBlock(new BlockPos(9, 1, 3), WarehouseContent.CABLE.get());
        for (int y = 0; y >= -1; y--) {
            h.setBlock(new BlockPos(10, y, 7), WarehouseContent.CABLE.get());
        }
        for (int x = 9; x > mouth.getX(); x--) {
            h.setBlock(new BlockPos(x, -1, 7), WarehouseContent.CABLE.get());
        }
        h.setBlock(mouth, facing(WarehouseContent.COUPLER.get(), Direction.SOUTH).setValue(CouplerBlock.TO, Direction.NORTH));
        WarehouseCraftGameTests.place(h, WarehouseContent.COUPLER.get(), A);
        h.setBlock(A, facing(WarehouseContent.COUPLER.get(), Direction.NORTH).setValue(CouplerBlock.TO, Direction.SOUTH));
        List<BlockPos> body = BlockPos.betweenClosedStream(from, from.offset(4, 2, 2)).map(BlockPos::immutable).toList();
        run(h, be(h, A), "immersiveengineering:crusher", "immersiveengineering:crusher", "wh_concasseur", body);
    }

    private static Item item(GameTestHelper h, String id) {
        Item i = ForgeRegistries.ITEMS.getValue(new ResourceLocation(id));
        need(h, i != null && i != Items.AIR, "absent du pack : " + id);
        return i;
    }

    /**
     * Critère 85 : le papier de verre de Create Crafts & Additions, à partir de canne à sucre et de diamants. L'Entrepôt trouve seul le
     * papier, la poudre du broyeur de Mekanism et l'assemblage ; la poudre d'un autre mod, interdite, reste dans son rack.
     */
    @GameTest(templateNamespace = "skyzer_beyond", template = "empty11x3x5", batch = "warehouse_pack_steps", timeoutTicks = 9000)
    public static void warehouse_pack_three_steps_two_mods(GameTestHelper h) {
        lane(h);
        CouplerBlockEntity c = WarehouseCraftGameTests.coupler(h, ForgeRegistries.BLOCKS.getValue(new ResourceLocation("mekanism:crusher")));
        h.setBlock(A.west(), facing(WarehouseContent.CRAFT_STATION.get(), Direction.NORTH));
        OutputBlockEntity out = WarehouseCraftGameTests.place(h, WarehouseContent.OUTPUT.get(), OUT);
        ItemKey goal = WarehouseCraftGameTests.key(item(h, "createaddition:diamond_grit_sandpaper")), gem = WarehouseCraftGameTests.key(Items.DIAMOND), cane = WarehouseCraftGameTests.key(Items.SUGAR_CANE);
        Item dust = item(h, "mekanism:dust_diamond");
        ItemKey other = ForgeRegistries.ITEMS.tags().getTag(ItemTags.create(new ResourceLocation("forge:dusts/diamond"))).stream()
                .filter(i -> i != dust).findFirst().map(WarehouseCraftGameTests::key).orElse(null);
        WarehouseCraftGameTests.stock(h, 0, gem, 10);
        WarehouseCraftGameTests.stock(h, 1, cane, 30);
        ServerPlayer p = TestPlayers.join(h, "wh_etapes");
        if (other != null) {
            WarehouseCraftGameTests.stock(h, 2, other, 20);
        }
        List<WarehouseService.Asked> said = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        h.onEachTick(() -> {
            power(h, A.south());
            WarehouseCraftGameTests.orders(h).forEach(o -> seen.add(o.wanted() + " " + o.card.result().key().token() + " (" + (o.card.machine().isEmpty() ? "table" : o.card.machine()) + ")"));
        });
        h.startSequence().thenIdle(20)
                .thenExecute(() -> {
                    need(h, c.machineId().equals("mekanism:crusher"), "machine : " + c.machineId());
                    need(h, other == null || svc(h).rule(p, be(h, MIDDLE), other, 0, true), "règle refusée");
                    svc(h).make(p, be(h, MIDDLE), goal, 6).thenAccept(said::add);
                })
                .thenWaitUntil(() -> h.assertTrue(!said.isEmpty(), "calcul en cours"))
                .thenExecute(() -> need(h, said.get(0).count() == 6, "refus : " + said.get(0).message().getString()))
                .thenWaitUntil(() -> h.assertTrue(WarehouseCraftGameTests.orders(h).isEmpty(),
                        "en cours : " + WarehouseCraftGameTests.orders(h).stream().map(o -> o.card.result().key().token() + " " + o.made + "/" + o.wanted() + " " + o.cause).toList()))
                .thenExecute(() -> {
                    org.apache.logging.log4j.LogManager.getLogger("skyzer-essais").info("[étapes] {} ; interdit : {}", seen, other == null ? "aucun" : other.token());
                    need(h, seen.size() == 3, "étapes : " + seen);
                    need(h, Bins.count(out.bin(), goal) == 6, "au Terminal : " + Bins.count(out.bin(), goal));
                    need(h, WarehouseCraftGameTests.all(h, gem) == 4 && WarehouseCraftGameTests.all(h, cane) == 24, "reste : " + WarehouseCraftGameTests.all(h, gem) + " diamants, " + WarehouseCraftGameTests.all(h, cane) + " cannes");
                    need(h, other == null || WarehouseCraftGameTests.all(h, other) == 20, "poudre interdite prise");
                    TestPlayers.leave(p);
                }).thenSucceed();
    }

    private static void run(GameTestHelper h, CouplerBlockEntity c, String machine, String recipes, String name, List<BlockPos> body) throws ReflectiveOperationException {
        OutputBlockEntity out = WarehouseCraftGameTests.place(h, WarehouseContent.OUTPUT.get(), OUT);
        ItemStack made = result(h, recipes, new ItemStack(Items.IRON_INGOT));
        ItemKey iron = WarehouseCraftGameTests.key(Items.IRON_INGOT), dust = ItemKey.of(made);
        need(h, !made.isEmpty() && made.getCount() == 1, "recette : " + made);
        WarehouseCraftGameTests.stock(h, 0, iron, 40);
        ServerPlayer p = TestPlayers.join(h, name);
        h.onEachTick(() -> body.forEach(b -> power(h, b)));
        h.startSequence().thenIdle(20)
                .thenExecute(() -> {
                    need(h, c.machineId().equals(machine), "machine : " + c.machineId());
                    org.apache.logging.log4j.LogManager.getLogger("skyzer-essais").info("[machines] {} : {} donne {}", machine, c.slots(h.getLevel().getGameTime()).stream().map(s -> s.key() + "=" + s.role()).toList(), made);
                    need(h, svc(h).order(p, be(h, MIDDLE), WarehouseCraftGameTests.card(machine, iron, dust), 12).count() == 12, "commande refusée");
                })
                .thenWaitUntil(() -> h.assertTrue(WarehouseCraftGameTests.orders(h).isEmpty(),
                        "en cours : " + WarehouseCraftGameTests.orders(h).stream().map(o -> o.made + "/" + o.wanted() + " " + o.cause + " " + c.cause()).toList()))
                .thenExecute(() -> {
                    need(h, Bins.count(out.bin(), dust) == 12, "au Terminal : " + Bins.count(out.bin(), dust));
                    need(h, WarehouseCraftGameTests.all(h, iron) == 28, "fer : " + WarehouseCraftGameTests.all(h, iron));
                    need(h, WarehouseCraftGameTests.ground(h, dust) == 0, "au sol : " + WarehouseCraftGameTests.ground(h, dust));
                    TestPlayers.leave(p);
                }).thenSucceed();
    }

    /** Le courant qu'un joueur amènerait par câble. */
    private static void power(GameTestHelper h, BlockPos at) {
        BlockEntity m = h.getBlockEntity(at);
        for (Direction d : Direction.values()) {
            if (m != null) {
                m.getCapability(ForgeCapabilities.ENERGY, d).ifPresent(e -> e.receiveEnergy(100_000, false));
            }
        }
    }

    /** Ce que donne vraiment la recette du pack, lue sans dépendre des deux mods. */
    @SuppressWarnings("unchecked")
    private static ItemStack result(GameTestHelper h, String type, ItemStack in) throws ReflectiveOperationException {
        for (Recipe<?> r : h.getLevel().getRecipeManager().getRecipes()) {
            if (!type.equals(String.valueOf(ForgeRegistries.RECIPE_TYPES.getKey(r.getType())))) {
                continue;
            }
            if (r instanceof Predicate<?> p ? ((Predicate<ItemStack>) p).test(in) : ((Ingredient) r.getClass().getField("input").get(r)).test(in)) {
                ItemStack out = r.getResultItem(h.getLevel().registryAccess());
                return out.isEmpty() ? ((List<ItemStack>) r.getClass().getMethod("getOutputDefinition").invoke(r)).get(0) : out;
            }
        }
        return ItemStack.EMPTY;
    }
}
