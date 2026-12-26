package fr.eriniumgroup.skyzer.mixin.bridge;

import fr.eriniumgroup.skyzer.domain.DomainAction;
import fr.eriniumgroup.skyzer.protection.guard.TerrainGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Born in Chaos : le Krampus change le sol en apparaissant, avant son premier tour. Personne ne l'a voulu : refusé dans tout Domaine. */
@Pseudo
@Mixin(targets = "net.mcreator.borninchaosv.procedures.KrampusPriNachalnomPrizyvieSushchnostiProcedure", remap = false)
public abstract class KrampusArrivalMixin {

    @Redirect(method = "execute", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/LevelAccessor;m_7731_(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z"), remap = false)
    private static boolean skyzer$notAtHome(LevelAccessor level, BlockPos pos, BlockState state, int flags) {
        return TerrainGuard.unknown(level, pos, DomainAction.BUILD, "born_in_chaos_v1:krampus") && level.setBlock(pos, state, flags);
    }
}
