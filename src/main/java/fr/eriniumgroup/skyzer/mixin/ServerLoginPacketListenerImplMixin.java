package fr.eriniumgroup.skyzer.mixin;

import fr.eriniumgroup.skyzer.sceau.SceauConfig;
import net.minecraft.server.network.ServerLoginPacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** Laisse au joueur le temps de saisir son mot de passe : la limite vanilla de 600 ticks (30 s) devient configurable. */
@Mixin(ServerLoginPacketListenerImpl.class)
public abstract class ServerLoginPacketListenerImplMixin {

    @ModifyConstant(method = "tick", constant = @Constant(intValue = 600))
    private int skyzer$loginTickLimit(int original) {
        try {
            if (SceauConfig.ENABLED.get()) {
                return Math.max(600, (SceauConfig.LOGIN_TIMEOUT_SECONDS.get() + 15) * 20);
            }
        } catch (RuntimeException ignored) {
            // configuration pas encore chargée
        }
        return original;
    }
}
