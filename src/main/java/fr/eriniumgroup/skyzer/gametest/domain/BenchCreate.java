package fr.eriniumgroup.skyzer.gametest.domain;

import com.simibubi.create.content.contraptions.piston.LinearActuatorBlockEntity;
import com.simibubi.create.content.fluids.OpenEndedPipe;
import com.simibubi.create.content.kinetics.base.DirectionalAxisKineticBlock;
import com.simibubi.create.content.kinetics.deployer.DeployerBlockEntity;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmBlockEntity;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmInteractionPoint;
import com.simibubi.create.content.logistics.depot.DepotBlockEntity;
import com.simibubi.create.content.logistics.funnel.FunnelBlock;
import fr.eriniumgroup.skyzer.protection.guard.ModBridge;
import net.createmod.catnip.math.BlockFace;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.List;

/** Cas de Create (E5.3). Les machines de l'étranger sont à lui, juste derrière la frontière. */
final class BenchCreate {

    private BenchCreate() {}

    private static Block create(String id) {
        return ForgeRegistries.BLOCKS.getValue(new ResourceLocation("create", id));
    }

    private static BlockState facing(Block b, Direction d) {
        return b.defaultBlockState().setValue(BlockStateProperties.FACING, d);
    }

    private static void motor(BenchSite s, int x, int y, int z, Direction shaft) {
        s.set(x, y, z, facing(create("creative_motor"), shaft));
    }

    /** Piston mécanique tourné vers l'ouest, quatre perches derrière lui, ce qu'il pousse devant lui. */
    private static void piston(BenchSite s, int x) {
        BlockState p = facing(create("mechanical_piston"), Direction.WEST);
        s.set(x, 1, 0, p);
        for (int i = 1; i <= 4; i++) {
            s.set(x + i, 1, 0, facing(create("piston_extension_pole"), Direction.WEST));
        }
        drive(s, x, true);
    }

    private static void drive(BenchSite s, int x, boolean first) {
        BlockState p = s.get(x, 1, 0);
        boolean vertical = ((DirectionalAxisKineticBlock) p.getBlock()).getRotationAxis(p) == Direction.Axis.Y;
        int side = first ? 1 : -1;
        s.set(x, vertical ? 1 - side : 1, vertical ? 0 : -side, vertical && side == 1 ? Blocks.STONE : Blocks.AIR);
        motor(s, x, vertical ? 1 + side : 1, vertical ? 0 : side,
                vertical ? first ? Direction.DOWN : Direction.UP : first ? Direction.NORTH : Direction.SOUTH);
    }

    /** Un moteur tourne dans un sens ou dans l'autre : si rien n'a bougé, on le met de l'autre côté. */
    private static void start(BenchSite s, int x) {
        if (s.level.getBlockEntity(s.at(x, 1, 0)) instanceof LinearActuatorBlockEntity be && !be.running) {
            drive(s, x, false);
        }
    }

    /** Le même montage : à cheval sur la frontière pour l'étranger, tout entier chez lui pour le propriétaire. */
    private static int shift(BenchSite s) {
        return s.stranger ? 0 : -8;
    }

    static List<BenchCase> cases() {
        return List.of(
                BenchCase.later("Create : foreuse", 120, s -> {
                    int x = s.from(0);
                    s.set(x - 1, 0, 0, Blocks.DIRT);
                    s.set(x, 0, 0, facing(create("mechanical_drill"), Direction.WEST));
                    motor(s, x + 1, 0, 0, Direction.WEST);
                }, s -> {}, s -> !s.is(s.from(0) - 1, 0, 0, Blocks.DIRT)),
                BenchCase.later("Create : scie sur un arbre à cheval", 250, s -> {
                    int o = shift(s);
                    s.set(o + 2, -1, 0, Blocks.DIRT);
                    for (int y = 0; y < 3; y++) {
                        s.set(o + 2, y, 0, Blocks.OAK_LOG);
                    }
                    for (int x = 1; x >= -2; x--) {
                        s.set(o + x, 2, 0, Blocks.OAK_LOG);
                    }
                    s.set(o + 3, 0, 0, facing(create("mechanical_saw"), Direction.WEST));
                    motor(s, o + 4, 0, 0, Direction.WEST);
                }, s -> {}, s -> !s.is(shift(s) - 2, 2, 0, Blocks.OAK_LOG)),
                BenchCase.later("Create : foreuse sur un engin", 200, s -> {
                    int o = shift(s);
                    s.set(o - 1, 1, 0, Blocks.DIRT);
                    s.set(o + 2, 1, 0, facing(create("mechanical_drill"), Direction.WEST));
                    piston(s, o + 3);
                }, s -> start(s, shift(s) + 3), s -> !s.is(shift(s) - 1, 1, 0, Blocks.DIRT)),
                BenchCase.later("Create : engin démonté chez le voisin", 200, s -> {
                    int o = shift(s);
                    s.set(o + 2, 1, 0, Blocks.GOLD_BLOCK);
                    piston(s, o + 3);
                }, s -> start(s, shift(s) + 3), s -> {
                    for (int x = -2; x <= 0; x++) {
                        if (s.is(shift(s) + x, 1, 0, Blocks.GOLD_BLOCK)) {
                            return true;
                        }
                    }
                    return false;
                }),
                BenchCase.later("Create : piston mécanique", 200, s -> {
                    int o = shift(s);
                    s.set(o + 1, 1, 0, Blocks.GOLD_BLOCK);
                    s.set(o, 1, 0, Blocks.IRON_BLOCK);
                    piston(s, o + 2);
                }, s -> start(s, shift(s) + 2), s -> !s.is(shift(s), 1, 0, Blocks.IRON_BLOCK)),
                BenchCase.later("Create : bras mécanique", 300, s -> {
                    int o = s.from(-3) - 1;
                    s.set(-1, 0, 0, create("depot"));
                    s.set(o + 1, 0, 2, create("depot"));
                    ((DepotBlockEntity) s.level.getBlockEntity(s.at(-1, 0, 0))).setHeldItem(new ItemStack(Items.DIAMOND));
                    s.set(o + 1, 0, 0, create("mechanical_arm"));
                    s.set(o + 1, 0, 1, create("cogwheel"));
                    motor(s, o + 1, -1, 1, Direction.UP);
                }, s -> {
                    int o = s.from(-3) - 1;
                    ArmBlockEntity arm = (ArmBlockEntity) s.level.getBlockEntity(s.at(o + 1, 0, 0));
                    @SuppressWarnings("unchecked") List<ArmInteractionPoint> in = (List<ArmInteractionPoint>) ModBridge.field(arm, "inputs");
                    @SuppressWarnings("unchecked") List<ArmInteractionPoint> out = (List<ArmInteractionPoint>) ModBridge.field(arm, "outputs");
                    in.add(ArmInteractionPoint.create(s.level, s.at(-1, 0, 0), s.get(-1, 0, 0)));
                    out.add(ArmInteractionPoint.create(s.level, s.at(o + 1, 0, 2), s.get(o + 1, 0, 2)));
                }, s -> ((DepotBlockEntity) s.level.getBlockEntity(s.at(-1, 0, 0))).getHeldItem().isEmpty()),
                BenchCase.later("Create : tuyau ouvert", 10, s -> {}, s -> {
                    OpenEndedPipe pipe = new OpenEndedPipe(new BlockFace(s.at(s.from(0), 0, 0), Direction.WEST));
                    pipe.manageSource(s.level);
                    pipe.provideHandler().ifPresent(h -> {
                        // un tuyau qui a un effet (l'eau éteint le feu) ne verse qu'une goutte par appel
                        for (int i = 0; i < 1000; i++) {
                            h.fill(new FluidStack(Fluids.WATER, 1), IFluidHandler.FluidAction.EXECUTE);
                        }
                    });
                }, s -> !s.get(s.from(0) - 1, 0, 0).getFluidState().isEmpty()),
                BenchCase.later("Create : déployeur", 300, s -> {
                    int x = s.from(0);
                    s.set(x, 0, 0, facing(create("deployer"), Direction.WEST));
                    BlockState d = s.get(x, 0, 0);
                    if (((DirectionalAxisKineticBlock) d.getBlock()).getRotationAxis(d) == Direction.Axis.Y) {
                        motor(s, x, -1, 0, Direction.UP);
                    } else {
                        motor(s, x, 0, 1, Direction.NORTH);
                    }
                }, s -> ((DeployerBlockEntity) s.level.getBlockEntity(s.at(s.from(0), 0, 0))).getPlayer()
                        .setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.OAK_PLANKS)), s -> s.is(s.from(0) - 2, 0, 0, Blocks.OAK_PLANKS)),
                BenchCase.later("Create : entonnoir sur un coffre", 80, s -> {
                    int x = s.from(0);
                    s.set(x - 1, 0, 0, Blocks.CHEST);
                    ((Container) s.level.getBlockEntity(s.at(x - 1, 0, 0))).setItem(0, new ItemStack(Items.DIAMOND, 16));
                    s.set(x, 0, 0, facing(create("andesite_funnel"), Direction.EAST).setValue(FunnelBlock.EXTRACTING, true));
                }, s -> {}, s -> ((Container) s.level.getBlockEntity(s.at(s.from(0) - 1, 0, 0))).countItem(Items.DIAMOND) < 16));
    }
}
