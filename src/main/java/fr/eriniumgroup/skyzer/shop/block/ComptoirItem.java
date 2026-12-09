package fr.eriniumgroup.skyzer.shop.block;

import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.core.permission.Perms;
import fr.eriniumgroup.skyzer.core.text.Texts;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;

/**
 * Objet du Comptoir. La pose réservée au staff vient de {@code ProtectedBlock.getStateForPlacement} (M0a) ; cet objet
 * ajoute seulement le message au joueur réel refusé.
 */
public final class ComptoirItem extends BlockItem {

    public ComptoirItem(Block block, Properties props) {
        super(block, props);
    }

    @Override
    public InteractionResult place(BlockPlaceContext ctx) {
        InteractionResult r = super.place(ctx);
        if (r == InteractionResult.FAIL && !ctx.getLevel().isClientSide
                && ctx.getPlayer() instanceof ServerPlayer sp && Guard.realPlayer(sp) && !Perms.isStaff(sp)) {
            sp.displayClientMessage(Texts.tr("shop.comptoir.place_denied"), true);
        }
        return r;
    }
}
