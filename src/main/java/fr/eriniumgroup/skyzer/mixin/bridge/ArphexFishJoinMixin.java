package fr.eriniumgroup.skyzer.mixin.bridge;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.Cod;
import net.minecraft.world.entity.animal.TropicalFish;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * ArPhEx tire au sort un crabe quand une morue ou un poisson tropical entre au monde, puis lit les blocs autour. Quand le poisson naît avec son
 * chunk, ce chunk n'est pas encore rendu au serveur : la lecture l'attend sur le fil même qui doit le finir, et le monde se fige pour toujours. Le
 * tirage est sauté tant que le chunk n'est pas prêt ; le poisson n'est pas marqué, il le passera à un prochain chargement.
 */
@Pseudo
@Mixin(targets = "net.arphex.procedures.EntityJoinsWorldProcedure", remap = false)
public abstract class ArphexFishJoinMixin {

    @Inject(method = "onEntityJoin", at = @At("HEAD"), cancellable = true, remap = false)
    private static void skyzer$waitForChunk(EntityJoinLevelEvent event, CallbackInfo ci) {
        Entity e = event.getEntity();
        if ((e instanceof Cod || e instanceof TropicalFish) && event.getLevel() instanceof ServerLevel level
                && level.getChunkSource().getChunkNow(e.getBlockX() >> 4, e.getBlockZ() >> 4) == null) {
            ci.cancel();
        }
    }
}
