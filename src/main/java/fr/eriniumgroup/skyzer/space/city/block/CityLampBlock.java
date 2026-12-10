package fr.eriniumgroup.skyzer.space.city.block;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/** Lanterne de la Cité : éteinte, ou allumée quand son quartier est rallumé. */
public class CityLampBlock extends Block {

    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    public CityLampBlock(Properties p) {
        super(p.lightLevel(s -> s.getValue(LIT) ? 14 : 0));
        registerDefaultState(stateDefinition.any().setValue(LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(LIT);
    }
}
