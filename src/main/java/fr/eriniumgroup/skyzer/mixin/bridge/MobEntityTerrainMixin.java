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
 * Comme {@link MobTerrainMixin}, pour les créatures, buts et projectiles qui changent le terrain sans événement ni règle de jeu : chaque classe est nommée, il n'y a pas
 * de garde générale (E5.3). Les noms du jeu sont ceux du jar livré : aucun de ces mods n'est dans l'environnement de développement.
 */
@Pseudo
@Mixin(targets = {
        "com.github.alexthe666.alexsmobs.entity.EntityOrca",
        "com.github.alexthe666.alexsmobs.entity.EntityMungus",
        "com.github.alexthe666.alexsmobs.entity.EntityFroststalker",
        "com.github.alexthe666.alexsmobs.entity.EntitySkunk$SprayGoal",
        "com.github.alexthe666.alexsmobs.entity.EntityTusklin",
        "com.github.alexthe666.alexsmobs.entity.EntityVoidPortal",
        "com.github.alexthe666.alexsmobs.entity.EntityGeladaMonkey$AIClearGrass",
        "com.github.alexthe666.alexsmobs.entity.ai.EndergradeAIBreakFlowers",
        "com.github.teamfossilsarcheology.fossil.entity.AncientLightningBolt",
        "com.github.teamfossilsarcheology.fossil.entity.ai.EatBlockGoal",
        "com.github.teamfossilsarcheology.fossil.entity.monster.Failuresaurus",
        "fuzs.mutantmonsters.world.entity.SkullSpirit",
        "net.saksolm.monsterexpansion.entity.ai.ignathos.IgnathosFuelGoal",
        "net.saksolm.monsterexpansion.entity.custom.effect.YellowLightningMarkerEntity",
        "net.saksolm.monsterexpansion.entity.custom.projectile.SupercooledOrbEntity"
}, remap = false)
public abstract class MobEntityTerrainMixin {

    @Redirect(method = "*", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/LevelAccessor;m_7731_(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z"), remap = false, expect = 0)
    private boolean skyzer$set(LevelAccessor level, BlockPos pos, BlockState state, int flags) {
        return GuardEvents.mobMayChange(level, pos) && level.setBlock(pos, state, flags);
    }

    @Redirect(method = "*", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/LevelAccessor;m_46961_(Lnet/minecraft/core/BlockPos;Z)Z"), remap = false, expect = 0)
    private boolean skyzer$destroy(LevelAccessor level, BlockPos pos, boolean drop) {
        return GuardEvents.mobMayChange(level, pos) && level.destroyBlock(pos, drop);
    }

    @Redirect(method = "*", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;m_7731_(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z"), remap = false, expect = 0)
    private boolean skyzer$setInLevel(Level level, BlockPos pos, BlockState state, int flags) {
        return GuardEvents.mobMayChange(level, pos) && level.setBlock(pos, state, flags);
    }

    @Redirect(method = "*", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;m_46961_(Lnet/minecraft/core/BlockPos;Z)Z"), remap = false, expect = 0)
    private boolean skyzer$destroyInLevel(Level level, BlockPos pos, boolean drop) {
        return GuardEvents.mobMayChange(level, pos) && level.destroyBlock(pos, drop);
    }

    @Redirect(method = "*", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;m_46597_(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)Z"), remap = false, expect = 0)
    private boolean skyzer$update(Level level, BlockPos pos, BlockState state) {
        return GuardEvents.mobMayChange(level, pos) && level.setBlockAndUpdate(pos, state);
    }

    /** Certaines lâchent le butin avant de casser : refuser la casse seule en donnerait sans fin. */
    @Redirect(method = "*", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/Block;m_49892_(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/BlockEntity;)V"), remap = false, expect = 0)
    private void skyzer$loot(BlockState state, LevelAccessor level, BlockPos pos, BlockEntity be) {
        if (GuardEvents.mobMayChange(level, pos)) {
            Block.dropResources(state, level, pos, be);
        }
    }
}
