package fr.eriniumgroup.skyzer.gametest;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.core.progress.SkyzerOrder;
import fr.eriniumgroup.skyzer.fusion.FusionContent;
import fr.eriniumgroup.skyzer.fusion.FusionCoreBlockEntity;
import fr.eriniumgroup.skyzer.fusion.FusionInventory;
import fr.eriniumgroup.skyzer.fusion.FusionMenu;
import fr.eriniumgroup.skyzer.fusion.FusionRecipe;
import fr.eriniumgroup.skyzer.fusion.FusionWebActions;
import fr.eriniumgroup.skyzer.fusion.port.EnergyPortBlockEntity;
import fr.eriniumgroup.skyzer.fusion.port.KineticPortBlockEntity;
import fr.eriniumgroup.skyzer.fusion.port.ManaPortBlockEntity;
import fr.eriniumgroup.skyzer.web.WebSessions;
import fr.eriniumgroup.skyzer.world.SkyzerMaterials;
import fr.eriniumgroup.skyzer.world.guardian.HeartItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;
import vazkii.botania.api.BotaniaForgeCapabilities;

/** Multiblock, ports et recettes de la Fusion (M15). */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class FusionGameTests {

    /** Noyau tourné vers le nord : le cube occupe x 0..2, y 1..3, z 0..2. */
    private static final BlockPos CORE = new BlockPos(1, 2, 0);
    private static final BlockPos MANA = new BlockPos(0, 2, 1);
    private static final BlockPos ENERGY = new BlockPos(2, 2, 1);
    private static final BlockPos KINETIC = new BlockPos(1, 3, 1);
    private static final BlockPos ITEMS = new BlockPos(1, 1, 1);
    private static final BlockPos MOTOR = new BlockPos(1, 4, 1);

    private static final String[] RECIPES = {"refined_fusionite", "fusion_alloy_ingot", "stellar_alloy_ingot",
            "fusion_engine", "fusion_tank", "fusion_plating", "messenger_upgrade_speed_ultimate",
            "messenger_upgrade_cargo_ultimate", "messenger_upgrade_dimensional_ultimate", "fusion_ring"};

    private FusionGameTests() {}

    private static void build(GameTestHelper h) {
        for (BlockPos p : BlockPos.betweenClosed(0, 1, 0, 2, 3, 2)) {
            h.setBlock(p.immutable(), FusionContent.CASING.get());
        }
        h.setBlock(new BlockPos(1, 2, 1), Blocks.AIR);
        h.setBlock(CORE, FusionContent.CORE.get());
        h.setBlock(MANA, FusionContent.MANA_PORT.get());
        h.setBlock(ENERGY, FusionContent.ENERGY_PORT.get());
        h.setBlock(KINETIC, FusionContent.KINETIC_PORT.get().defaultBlockState()
                .setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y));
        h.setBlock(ITEMS, FusionContent.ITEM_PORT.get());
    }

    private static void motor(GameTestHelper h) {
        Block motor = ForgeRegistries.BLOCKS.getValue(new ResourceLocation("create", "creative_motor"));
        BlockState state = motor.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.DOWN);
        h.setBlock(MOTOR, state);
    }

    private static void demolish(GameTestHelper h) {
        h.setBlock(MOTOR, Blocks.AIR);
        for (BlockPos p : BlockPos.betweenClosed(0, 1, 0, 2, 3, 2)) {
            h.setBlock(p.immutable(), Blocks.AIR);
        }
    }

    private static FusionCoreBlockEntity core(GameTestHelper h) {
        return (FusionCoreBlockEntity) h.getBlockEntity(CORE);
    }

    private static boolean produced(GameTestHelper h) {
        FusionInventory inv = core(h).inventory();
        for (int i = FusionInventory.FIRST_OUTPUT; i < FusionInventory.SIZE; i++) {
            if (inv.getStackInSlot(i).is(SkyzerMaterials.REFINED_FUSIONITE.get())) {
                return true;
            }
        }
        return false;
    }

    private static void fill(GameTestHelper h) {
        core(h).inventory().setStackInSlot(0, new ItemStack(SkyzerMaterials.RAW_FUSIONITE.get()));
        ((ManaPortBlockEntity) h.getBlockEntity(MANA)).receiveMana(10_000);
        ((EnergyPortBlockEntity) h.getBlockEntity(ENERGY)).receiveEnergy(20_000, false);
    }

    @GameTest(template = "empty3x3x3", batch = "m15Forme")
    public static void noyauSeForme(GameTestHelper h) {
        build(h);
        core(h).revalidate();
        boolean formed = core(h).structure().formed();
        String why = core(h).structure().missing() + " " + core(h).structure().wrong();
        demolish(h);
        h.assertTrue(formed, "structure non formée : " + why);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void toutesLesRecettesDeDemoChargees(GameTestHelper h) {
        for (String name : RECIPES) {
            // Cité active : les trois améliorations ultimes sont remplacées par leur version « city/ »
            boolean fromCity = name.endsWith("_ultimate") && fr.eriniumgroup.skyzer.space.city.City.active();
            ResourceLocation id = SkyzerBeyond.id((fromCity ? "city/" : "fusion/") + name);
            h.assertTrue(h.getLevel().getRecipeManager().byKey(id).orElse(null) instanceof FusionRecipe,
                    "recette absente : " + id);
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void recetteActeIIIExigeLesTroisCoeurs(GameTestHelper h) {
        FusionRecipe recipe = (FusionRecipe) h.getLevel().getRecipeManager()
                .byKey(SkyzerBeyond.id("fusion/stellar_alloy_ingot")).orElseThrow();
        SimpleContainer box = new SimpleContainer(FusionInventory.FIRST_OUTPUT);
        for (int i = 0; i < recipe.inputs().size(); i++) {
            var in = recipe.inputs().get(i);
            box.setItem(i, in.ingredient().getItems()[0].copyWithCount(in.count()));
        }
        h.assertTrue(recipe.plan(box).isEmpty(), "recette sans les Cœurs");
        for (SkyzerOrder order : SkyzerOrder.values()) {
            box.setItem(FusionInventory.FIRST_HEART + order.ordinal(), new ItemStack(HeartItem.of(order)));
        }
        h.assertTrue(recipe.plan(box).isPresent(), "recette refusée avec les Cœurs");
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "m15Mana")
    public static void portDeManaRecoitParCapability(GameTestHelper h) {
        h.setBlock(MANA, FusionContent.MANA_PORT.get());
        var port = (ManaPortBlockEntity) h.getBlockEntity(MANA);
        var receiver = port.getCapability(BotaniaForgeCapabilities.MANA_RECEIVER).orElse(null);
        h.assertTrue(receiver != null, "capability de mana absente");
        receiver.receiveMana(1000);
        int mana = port.getCurrentMana();
        h.setBlock(MANA, Blocks.AIR);
        h.assertTrue(mana == 1000, "mana : " + mana);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "m15Energie")
    public static void portDEnergieRecoitDesFE(GameTestHelper h) {
        h.setBlock(ENERGY, FusionContent.ENERGY_PORT.get());
        var energy = h.getBlockEntity(ENERGY).getCapability(ForgeCapabilities.ENERGY).orElse(null);
        h.assertTrue(energy != null, "capability d'énergie absente");
        int accepted = energy.receiveEnergy(50_000, false);
        h.setBlock(ENERGY, Blocks.AIR);
        h.assertTrue(accepted == 20_000, "accepté : " + accepted);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "m15Vitesse", timeoutTicks = 200)
    public static void portCinetiqueLitLaVitesse(GameTestHelper h) {
        build(h);
        motor(h);
        h.runAfterDelay(30, () -> {
            float speed = Math.abs(((KineticPortBlockEntity) h.getBlockEntity(KINETIC)).getSpeed());
            demolish(h);
            h.assertTrue(speed > 0, "aucune rotation lue");
            h.succeed();
        });
    }

    @GameTest(template = "empty3x3x3", batch = "m15Complete", timeoutTicks = 600)
    public static void recetteCompleteAvecLesTroisEntrees(GameTestHelper h) {
        build(h);
        motor(h);
        h.runAfterDelay(10, () -> {
            fill(h);
            h.succeedWhen(() -> {
                h.assertTrue(produced(h), "pas encore de lingot : " + core(h).status());
                long mana = core(h).mana(), energy = core(h).energy();
                h.assertTrue(mana == 5_000 && energy == 10_000, "consommation inexacte : " + mana + " mana, " + energy + " FE");
                h.assertTrue(core(h).inventory().getStackInSlot(0).isEmpty(), "entrée non consommée");
            });
        });
    }

    @GameTest(template = "empty3x3x3", batch = "m15SansRotation", timeoutTicks = 400)
    public static void sansRotationRienNeSort(GameTestHelper h) {
        build(h);
        h.runAfterDelay(10, () -> {
            fill(h);
            h.runAfterDelay(150, () -> {
                boolean out = produced(h);
                String status = core(h).status();
                long mana = core(h).mana();
                core(h).inventory().setStackInSlot(0, ItemStack.EMPTY);
                demolish(h);
                h.assertTrue(!out && "rotation".equals(status) && mana == 10_000, "état : " + status + ", mana " + mana);
                h.succeed();
            });
        });
    }

    @GameTest(template = "empty3x3x3", batch = "m15Retrait", timeoutTicks = 600)
    public static void entreeRetireeNeFaitRienPerdre(GameTestHelper h) {
        build(h);
        motor(h);
        h.runAfterDelay(10, () -> {
            fill(h);
            h.runAfterDelay(40, () -> {
                core(h).inventory().setStackInSlot(0, ItemStack.EMPTY);
                int progress = core(h).progress();
                long mana = core(h).mana(), energy = core(h).energy();
                h.runAfterDelay(40, () -> {
                    boolean kept = progress > 0 && core(h).progress() == progress && core(h).mana() == mana
                            && core(h).energy() == energy;
                    String status = core(h).status();
                    core(h).abandon();
                    int after = core(h).progress();
                    boolean paid = core(h).mana() == mana && core(h).energy() == energy;
                    demolish(h);
                    h.assertTrue(after == 0 && paid, "fusion abandonnée encore tenue : " + after);
                    h.assertTrue(kept && "inputs".equals(status), "fusion perdue : " + status + ", " + progress);
                    h.succeed();
                });
            });
        });
    }

    @GameTest(template = "empty3x3x3", batch = "m15Partage")
    public static void portTenuParUnAutreNoyauRefuse(GameTestHelper h) {
        build(h);
        core(h).revalidate();
        // second cube à l'est, qui partage le port d'énergie (centre de sa face ouest)
        BlockPos second = new BlockPos(3, 2, 0);
        for (BlockPos p : BlockPos.betweenClosed(3, 1, 0, 4, 3, 2)) {
            h.setBlock(p.immutable(), FusionContent.CASING.get());
        }
        h.setBlock(new BlockPos(3, 2, 1), Blocks.AIR);
        h.setBlock(second, FusionContent.CORE.get());
        h.setBlock(new BlockPos(4, 2, 1), FusionContent.MANA_PORT.get());
        h.setBlock(new BlockPos(3, 3, 1), FusionContent.KINETIC_PORT.get().defaultBlockState()
                .setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y));
        var other = (FusionCoreBlockEntity) h.getBlockEntity(second);
        other.revalidate();
        boolean first = core(h).structure().formed(), formed = other.structure().formed();
        for (BlockPos p : BlockPos.betweenClosed(3, 1, 0, 4, 3, 2)) {
            h.setBlock(p.immutable(), Blocks.AIR);
        }
        demolish(h);
        h.assertTrue(first && !formed, "port partagé : " + first + " / " + formed);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "m15Demontage")
    public static void portDemonteGardeSonContenu(GameTestHelper h) {
        h.setBlock(MANA, FusionContent.MANA_PORT.get());
        ((ManaPortBlockEntity) h.getBlockEntity(MANA)).receiveMana(1234);
        var drops = Block.getDrops(h.getBlockState(MANA), h.getLevel(), h.absolutePos(MANA), h.getBlockEntity(MANA));
        h.setBlock(MANA, Blocks.AIR);
        int kept = drops.isEmpty() || drops.get(0).getTag() == null ? -1
                : drops.get(0).getTag().getCompound("BlockEntityTag").getInt("Mana");
        h.assertTrue(kept == 1234, "mana gardé : " + kept);
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "m15Distance")
    public static void actionLointaineRefusee(GameTestHelper h) {
        h.setBlock(CORE, FusionContent.CORE.get());
        ServerPlayer p = TestPlayers.join(h, "m15Distance");
        p.setGameMode(GameType.SURVIVAL);
        BlockPos at = h.absolutePos(CORE);
        p.containerMenu = new FusionMenu(1, p.getInventory(), at);
        WebSessions.open(p, FusionWebActions.SCREEN, at);
        p.teleportTo(at.getX() + 20, at.getY(), at.getZ());
        FusionWebActions.togglePause(p);
        boolean far = core(h).paused();
        p.teleportTo(at.getX() + 0.5, at.getY(), at.getZ() - 2);
        FusionWebActions.togglePause(p);
        boolean near = core(h).paused();
        WebSessions.close(p, FusionWebActions.SCREEN);
        TestPlayers.leave(p);
        h.setBlock(CORE, Blocks.AIR);
        h.assertTrue(!far, "action lointaine acceptée");
        h.assertTrue(near, "action proche refusée");
        h.succeed();
    }
}
