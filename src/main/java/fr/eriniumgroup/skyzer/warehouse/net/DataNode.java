package fr.eriniumgroup.skyzer.warehouse.net;

import net.minecraft.world.level.block.state.BlockState;

/** Bloc qui laisse passer les données vers ses six voisins : câble, rail avec câble, et tout bloc de l'Entrepôt. */
public interface DataNode {

    default boolean carriesData(BlockState state) {
        return true;
    }
}
