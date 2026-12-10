package fr.eriniumgroup.skyzer.contracts.block;

import fr.eriniumgroup.skyzer.contracts.web.ContractsScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;

/** Le Tableau des Contrats : ouvre la page des Contrats. */
public final class ContractBoardBlock extends WallPanelBlock {

    static Block create() {
        return new ContractBoardBlock(BlockBehaviour.Properties.of().noOcclusion().lightLevel(s -> 7));
    }

    private ContractBoardBlock(BlockBehaviour.Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(FACING, defaultFacing()));
    }

    @Override
    protected int margin() {
        return 0;
    }

    @Override
    protected void open(ServerPlayer player, BlockPos pos) {
        ContractsScreen.open(player, pos);
    }
}
