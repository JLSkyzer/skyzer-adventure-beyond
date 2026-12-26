package fr.eriniumgroup.skyzer.domain.net;

import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.crew.CrewIndex;
import fr.eriniumgroup.skyzer.domain.Domain;
import fr.eriniumgroup.skyzer.domain.DomainAccess;
import fr.eriniumgroup.skyzer.domain.DomainIndex;
import fr.eriniumgroup.skyzer.domain.DomainOwner;
import fr.eriniumgroup.skyzer.domain.DomainService;
import fr.eriniumgroup.skyzer.domain.DomainWatch;
import fr.eriniumgroup.skyzer.domain.Plot;
import fr.eriniumgroup.skyzer.domain.Relation;
import fr.eriniumgroup.skyzer.economy.Money;
import net.minecraft.ChatFormatting;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Tient le client au courant des Domaines autour de lui, et annonce leur nom quand on y entre. */
public final class DomainTracker {

    /** Rayon envoyé, en chunks : jamais la liste complète. */
    public static final int RADIUS = 32;
    /** Couleurs d'un Domaine personnel, tirées de l'identifiant du joueur. */
    private static final int[] COLORS = {0x7FB069, 0xD9A441, 0x5FA8D3, 0xC96F4A, 0x9B7EDE, 0x4FB8A5, 0xD46A8C, 0xA8A15A};

    private record Seen(ResourceKey<Level> dim, ChunkPos at, int revision, List<DomainArea> areas) {}

    private static final Map<UUID, Seen> SENT = new HashMap<>();
    private static final Map<UUID, UUID> INSIDE = new HashMap<>();
    private static final Map<UUID, UUID> IN_PLOT = new HashMap<>();

    private DomainTracker() {}

    /** Une fois par seconde pour chaque joueur. */
    public static void tick(ServerPlayer p) {
        sync(p, false);
        Domain here = DomainIndex.at(p.level().dimension(), p.blockPosition());
        UUID before = here == null ? INSIDE.remove(p.getUUID()) : INSIDE.put(p.getUUID(), here.id());
        if (here != null && !here.id().equals(before)) {
            p.displayClientMessage(DomainService.title(here).copy().withStyle(s -> s.withColor(color(here))), true);
            DomainWatch.entered(p, here);
        } else if (here == null && before != null) {
            p.displayClientMessage(Texts.tr("domain.title.wild").withStyle(ChatFormatting.GRAY), true);
        }
        Plot plot = here == null ? null : here.plotAt(p.blockPosition());
        UUID was = plot == null ? IN_PLOT.remove(p.getUUID()) : IN_PLOT.put(p.getUUID(), plot.id());
        if (plot != null && !plot.id().equals(was)) {
            p.displayClientMessage(plot.open() ? Texts.tr(plot.offer() == Plot.Offer.RENT ? "domain.plot.to_rent" : "domain.plot.to_buy",
                    plot.name(), Money.format(plot.price(), Money.locale(p))) : plot.held()
                    ? Texts.tr("domain.plot.held", plot.name(), plot.holderName()) : Texts.tr("domain.plot.free", plot.name()), true);
        }
    }

    public static void sync(ServerPlayer p, boolean force) {
        Seen last = SENT.get(p.getUUID());
        ResourceKey<Level> dim = p.level().dimension();
        if (!force && last != null && last.dim() == dim && last.at().equals(p.chunkPosition()) && last.revision() == DomainIndex.revision()) {
            return;
        }
        List<DomainArea> now = around(p, p.chunkPosition(), RADIUS);
        SENT.put(p.getUUID(), new Seen(dim, p.chunkPosition(), DomainIndex.revision(), now));
        if (force || last == null || last.dim() != dim || !now.equals(last.areas())) {
            DomainNetwork.areas(p, now);
        }
    }

    /** Domaines visibles de ce joueur qui touchent ce carré. */
    public static List<DomainArea> around(ServerPlayer p, ChunkPos center, int radius) {
        List<DomainArea> l = new ArrayList<>();
        MinecraftServer server = p.server;
        for (Domain d : DomainService.get(server).all()) {
            if (d.dim() != p.level().dimension()) {
                continue;
            }
            Relation relation = DomainAccess.relation(d, p.getUUID());
            if (!d.visible() && relation == Relation.STRANGER) {
                continue;
            }
            Set<Long> chunks = d.chunks();
            if (chunks.stream().anyMatch(c -> Math.abs(ChunkPos.getX(c) - center.x) <= radius && Math.abs(ChunkPos.getZ(c) - center.z) <= radius)) {
                l.add(new DomainArea(d.id(), DomainService.title(d), color(d), relation, chunks.stream().mapToLong(Long::longValue).toArray()));
            }
        }
        return l;
    }

    public static int color(Domain d) {
        DomainOwner o = d.owner();
        CrewIndex.Info crew = o.crew() ? CrewIndex.byId(o.id()) : null;
        return crew != null ? crew.color() & 0xFFFFFF : COLORS[Math.floorMod(o.id().hashCode(), COLORS.length)];
    }

    public static void forget(UUID player) {
        SENT.remove(player);
        INSIDE.remove(player);
        IN_PLOT.remove(player);
    }

    public static void clear() {
        SENT.clear();
        INSIDE.clear();
        IN_PLOT.clear();
    }
}
