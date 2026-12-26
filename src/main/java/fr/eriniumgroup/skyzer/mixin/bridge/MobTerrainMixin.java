package fr.eriniumgroup.skyzer.mixin.bridge;

import fr.eriniumgroup.skyzer.protection.guard.GuardEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Procédures (statiques) de Born in Chaos et d'ArPhEx qui changent le terrain sans événement ni règle de jeu : chaque classe est nommée, il n'y a pas
 * de garde générale (E5.3). Les noms du jeu sont ceux du jar livré : aucun de ces mods n'est dans l'environnement de développement.
 */
@Pseudo
@Mixin(targets = {
        "net.arphex.procedures.AntArsonistQueenOnEntityTickUpdateProcedure",
        "net.arphex.procedures.AntArsonistWorkerOnEntityTickUpdateProcedure",
        "net.arphex.procedures.AoEflameProjectileHitsBlockProcedure",
        "net.arphex.procedures.CrabConstrictorOnEntityTickUpdateProcedure",
        "net.arphex.procedures.DwellerLifestealProcedure",
        "net.arphex.procedures.EntityDiesProcedure",
        "net.arphex.procedures.FunnelWebOnEntityTickUpdateProcedure",
        "net.arphex.procedures.JudgementBlastWhileProjectileFlyingTickProcedure",
        "net.arphex.procedures.LocustTickProcedure",
        "net.arphex.procedures.MothTickProcedure",
        "net.arphex.procedures.SolfTickProcedure",
        "net.arphex.procedures.SpiderInfestorOnEntityTickUpdateProcedure",
        "net.arphex.procedures.SpiderMothTickProcedure",
        "net.arphex.procedures.SpiderObstructerOnEntityTickUpdateProcedure",
        "net.mcreator.borninchaosv.procedures.EvilCarvedPumpkinPProcedure",
        "net.mcreator.borninchaosv.procedures.FelsteedParProcedure",
        "net.mcreator.borninchaosv.procedures.FirelightDeathTimeIsReachedProcedure",
        "net.mcreator.borninchaosv.procedures.FragileScorchedPlanksPProcedure",
        "net.mcreator.borninchaosv.procedures.HeadlesPProcedure",
        "net.mcreator.borninchaosv.procedures.HewnScorchedLogPProcedure",
        "net.mcreator.borninchaosv.procedures.HoundTrapPriStolknovieniiSushchnostiSBlokomProcedure",
        "net.mcreator.borninchaosv.procedures.IntoxicatindBombKoghdaSnariadPriziemliaietsiaNaBlokProcedure",
        "net.mcreator.borninchaosv.procedures.KrampusPriObnovlieniiTikaSushchnostiProcedure",
        "net.mcreator.borninchaosv.procedures.LifestealerPriObnovlieniiTikaSushchnostiProcedure",
        "net.mcreator.borninchaosv.procedures.LifestealerTicProcedure",
        "net.mcreator.borninchaosv.procedures.LordPumpkinheadHeadPriObnovlieniiTikaSushchnostiProcedure",
        "net.mcreator.borninchaosv.procedures.LordPumpkinheadPriObnovlieniiTikaSushchnostiProcedure",
        "net.mcreator.borninchaosv.procedures.LordPumpkinheadTicProcedure",
        "net.mcreator.borninchaosv.procedures.MotherSpiderDeathTimeIsReachedProcedure",
        "net.mcreator.borninchaosv.procedures.NightmareStalkerGonProcedure",
        "net.mcreator.borninchaosv.procedures.PuddleofstimulationproProcedure",
        "net.mcreator.borninchaosv.procedures.PumpkinBombPriObnovlieniiTikaSushchnostiProcedure",
        "net.mcreator.borninchaosv.procedures.PumpkinheadPriObnovlieniiTaktaSushchnostiProcedure",
        "net.mcreator.borninchaosv.procedures.SerPumpkinheadGProcedure",
        "net.mcreator.borninchaosv.procedures.SnowStormKazhdyiTikVoVriemiaEffiektaProcedure",
        "net.mcreator.borninchaosv.procedures.WithoutHorsePProcedure"
}, remap = false)
public abstract class MobTerrainMixin {

    @Redirect(method = "*", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/LevelAccessor;m_7731_(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z"), remap = false, expect = 0)
    private static boolean skyzer$set(LevelAccessor level, BlockPos pos, BlockState state, int flags) {
        return GuardEvents.mobMayChange(level, pos) && level.setBlock(pos, state, flags);
    }

    @Redirect(method = "*", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/LevelAccessor;m_46961_(Lnet/minecraft/core/BlockPos;Z)Z"), remap = false, expect = 0)
    private static boolean skyzer$destroy(LevelAccessor level, BlockPos pos, boolean drop) {
        return GuardEvents.mobMayChange(level, pos) && level.destroyBlock(pos, drop);
    }

    @Redirect(method = "*", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;m_7731_(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z"), remap = false, expect = 0)
    private static boolean skyzer$setInLevel(Level level, BlockPos pos, BlockState state, int flags) {
        return GuardEvents.mobMayChange(level, pos) && level.setBlock(pos, state, flags);
    }

    @Redirect(method = "*", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;m_46961_(Lnet/minecraft/core/BlockPos;Z)Z"), remap = false, expect = 0)
    private static boolean skyzer$destroyInLevel(Level level, BlockPos pos, boolean drop) {
        return GuardEvents.mobMayChange(level, pos) && level.destroyBlock(pos, drop);
    }

    @Redirect(method = "*", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;m_46597_(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)Z"), remap = false, expect = 0)
    private static boolean skyzer$update(Level level, BlockPos pos, BlockState state) {
        return GuardEvents.mobMayChange(level, pos) && level.setBlockAndUpdate(pos, state);
    }

    /** Certaines lâchent le butin avant de casser : refuser la casse seule en donnerait sans fin. */
    @Redirect(method = "*", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/Block;m_49892_(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/BlockEntity;)V"), remap = false, expect = 0)
    private static void skyzer$loot(BlockState state, LevelAccessor level, BlockPos pos, BlockEntity be) {
        if (GuardEvents.mobMayChange(level, pos)) {
            Block.dropResources(state, level, pos, be);
        }
    }
}
