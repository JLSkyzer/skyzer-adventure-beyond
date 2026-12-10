package fr.eriniumgroup.skyzer.contracts.profile;

import fr.eriniumgroup.skyzer.contracts.ContractsConfig;
import fr.eriniumgroup.skyzer.essentials.util.Hidden;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.registries.ForgeRegistries;

/** Particules des cosmétiques actifs ; rien pour un joueur invisible, dissimulé ou spectateur. */
public final class CosmeticTicker {

    private CosmeticTicker() {}

    public static void onTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END
                || event.getServer().getTickCount() % ContractsConfig.get(ContractsConfig.COSMETIC_INTERVAL_TICKS, 10) != 0
                || !ContractsConfig.enabled() || event.getServer().getPlayerList().getPlayers().isEmpty()) {
            return;
        }
        CosmeticService cosmetics = CosmeticService.get(event.getServer());
        for (ServerPlayer p : event.getServer().getPlayerList().getPlayers()) {
            if (p.isSpectator() || p.isInvisible() || Hidden.isHidden(p)) {
                continue;
            }
            cosmetics.activeParticle(p.getUUID()).ifPresent(def -> {
                ResourceLocation id = ResourceLocation.tryParse(def.particle());
                ParticleType<?> type = id == null ? null : ForgeRegistries.PARTICLE_TYPES.getValue(id);
                if (type instanceof SimpleParticleType simple) {
                    p.serverLevel().sendParticles(simple, p.getX(), p.getY() + 1, p.getZ(), def.count(), 0.3, 0.5, 0.3,
                            0.0);
                }
            });
        }
    }
}
