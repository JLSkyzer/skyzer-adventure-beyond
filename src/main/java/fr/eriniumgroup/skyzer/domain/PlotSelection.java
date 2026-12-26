package fr.eriniumgroup.skyzer.domain;

import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.domain.web.DomainScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Délimiter une Parcelle par deux clics dans le monde (E6). */
public final class PlotSelection {

    private record Pending(UUID domain, @Nullable BlockPos first, long until) {}

    private static final long PATIENCE = 5 * 60_000L;
    private static final Map<UUID, Pending> PENDING = new HashMap<>();

    private PlotSelection() {}

    public static void begin(ServerPlayer p, Domain d) {
        PENDING.put(p.getUUID(), new Pending(d.id, null, DomainService.now() + PATIENCE));
        p.displayClientMessage(Texts.tr("domain.plot.corner1"), true);
    }

    static void onClick(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !PENDING.containsKey(p.getUUID())) {
            return;
        }
        Pending s = PENDING.get(p.getUUID());
        Domain d = DomainIndex.byId(s.domain());
        if (d == null || s.until() < DomainService.now()) {
            PENDING.remove(p.getUUID());
            return;
        }
        e.setCanceled(true);
        if (e.getHand() != InteractionHand.MAIN_HAND) {
            return;
        }
        BlockPos at = e.getPos().immutable();
        if (DomainIndex.at(p.level().dimension(), at) != d) {
            p.displayClientMessage(DomainResult.fail("plot_outside").text(), true);
            return;
        }
        p.serverLevel().sendParticles(p, ParticleTypes.END_ROD, true, at.getX() + .5, at.getY() + 1.2, at.getZ() + .5, 12, .2, .4, .2, .01);
        if (s.first() == null) {
            PENDING.put(p.getUUID(), new Pending(s.domain(), at, DomainService.now() + PATIENCE));
            p.displayClientMessage(Texts.tr("domain.plot.corner2"), true);
            return;
        }
        PENDING.remove(p.getUUID());
        DomainScreen.openPlots(p, d, DomainPlots.create(DomainService.get(p.server), p, d, s.first(), at, ""));
    }

    static void forget(UUID player) {
        PENDING.remove(player);
    }
}
