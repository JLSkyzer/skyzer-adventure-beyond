package fr.eriniumgroup.skyzer.shop.block;

import fr.eriniumgroup.skyzer.protection.OwnedBlockEntity;
import fr.eriniumgroup.skyzer.shop.ShopContent;
import fr.eriniumgroup.skyzer.shop.ShopService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Entité du Comptoir : un propriétaire (le staff qui l'a posé), et l'enregistrement de sa position auprès du
 * {@link ShopService}, au chargement comme à la pose (pose par commande ou par le {@code .schem} du spawn comprises).
 */
public final class ComptoirBlockEntity extends OwnedBlockEntity {

    public ComptoirBlockEntity(BlockPos pos, BlockState state) {
        super(ShopContent.COMPTOIR_BE.get(), pos, state);
    }

    public GlobalPos globalPos() {
        return GlobalPos.of(level.dimension(), worldPosition);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel sl) {
            GlobalPos at = GlobalPos.of(sl.dimension(), worldPosition);
            // SkyzerData n'accepte que le fil serveur ; un chargement hors de ce fil enregistre au tick suivant.
            if (sl.getServer().isSameThread()) {
                ShopService.get(sl.getServer()).registerComptoir(at);
            } else {
                sl.getServer().execute(() -> ShopService.get(sl.getServer()).registerComptoir(at));
            }
        }
    }
}
