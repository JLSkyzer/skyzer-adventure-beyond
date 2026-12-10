package fr.eriniumgroup.skyzer.contracts.block;

import fr.eriniumgroup.skyzer.contracts.web.PlaqueScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/** Plaque d'un Ordre : réputation, paliers et Contrats de cet Ordre. */
public final class OrderPlaqueBlock extends WallPanelBlock {

    public static final EnumProperty<PlaqueOrder> ORDER = EnumProperty.create("order", PlaqueOrder.class);

    static Block create() {
        return new OrderPlaqueBlock(BlockBehaviour.Properties.of().noOcclusion().lightLevel(s -> 7));
    }

    private OrderPlaqueBlock(BlockBehaviour.Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(FACING, defaultFacing()).setValue(ORDER, PlaqueOrder.SEVE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        super.createBlockStateDefinition(b);
        b.add(ORDER);
    }

    @Override
    protected int margin() {
        return 2;
    }

    @Override
    protected void open(ServerPlayer player, BlockPos pos) {
        PlaqueScreen.open(player, pos);
    }
}
