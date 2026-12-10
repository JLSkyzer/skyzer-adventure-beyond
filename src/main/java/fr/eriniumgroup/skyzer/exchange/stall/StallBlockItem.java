package fr.eriniumgroup.skyzer.exchange.stall;

import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.protection.zone.ZoneService;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;

/** Pose d'un Étal : refusée dans toute zone protégée, sans aucune exception (§9.2, jamais au spawn). */
public final class StallBlockItem extends BlockItem {

    public StallBlockItem(Block block, Properties p) {
        super(block, p);
    }

    @Override
    public InteractionResult place(BlockPlaceContext ctx) {
        if (ctx.getLevel() instanceof ServerLevel level
                && ZoneService.get(level.getServer()).at(level.dimension(), ctx.getClickedPos()).isPresent()) {
            if (ctx.getPlayer() instanceof ServerPlayer p && p.connection != null) {
                p.displayClientMessage(Texts.tr("exchange.stall.zone_refused"), true);
                p.containerMenu.sendAllDataToRemote(); // le client avait déjà retiré l'objet de sa main
            }
            return InteractionResult.FAIL;
        }
        return super.place(ctx);
    }
}
