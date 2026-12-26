package fr.eriniumgroup.skyzer.mixin.bridge;

import fr.eriniumgroup.skyzer.domain.DomainAction;
import fr.eriniumgroup.skyzer.domain.DomainIndex;
import fr.eriniumgroup.skyzer.protection.guard.Actor;
import fr.eriniumgroup.skyzer.protection.guard.TerrainGuard;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** FTB Ultimine : chaque bloc de la sélection est contrôlé, pas seulement le premier. */
@Pseudo
@Mixin(targets = "dev.ftb.mods.ftbultimine.FTBUltiminePlayerData", remap = false)
public abstract class UltimineMixin {

    @Shadow(remap = false)
    private List<BlockPos> cachedBlocks;

    @Inject(method = "updateBlocks", at = @At("RETURN"), remap = false)
    private void skyzer$ownBlocks(ServerPlayer player, BlockPos origin, Direction side, boolean findOrigin, int max, CallbackInfoReturnable<?> cir) {
        if (cachedBlocks != null && !DomainIndex.isEmpty()) {
            cachedBlocks = cachedBlocks.stream().filter(p -> TerrainGuard.allows(player.level(), p, Actor.of(player), DomainAction.BUILD)).toList();
        }
    }
}
