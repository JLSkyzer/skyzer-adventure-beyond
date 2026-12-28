package fr.eriniumgroup.skyzer.domain;

import fr.eriniumgroup.skyzer.essentials.rtp.RtpService;
import fr.eriniumgroup.skyzer.essentials.teleport.TeleportService;
import fr.eriniumgroup.skyzer.essentials.teleport.TeleportTarget;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/** Acheter et régler les améliorations de la Balise (E4.6). */
public final class DomainUpgrades {

    public static final int WELCOME_MAX = 120;

    private DomainUpgrades() {}

    public static long cents(Upgrade.Cost c) {
        return Math.round(c.cents() * DomainConfig.upgradeFactor());
    }

    /** Matériaux réellement demandés : une part dont le mod a disparu ne bloque pas l'achat. */
    public static List<Upgrade.Part> parts(Upgrade.Cost c) {
        return c.parts().stream().filter(x -> x.item() != Items.AIR).toList();
    }

    public static DomainResult buy(DomainService s, ServerPlayer p, Domain d, Upgrade u) {
        DomainResult no = s.refusal(p, d);
        if (no != null) {
            return no;
        }
        int next = d.level(u) + 1;
        if (next > u.max()) {
            return DomainResult.fail("upgrade_max");
        }
        if (d.suspended()) {
            return DomainResult.fail("upkeep_late");
        }
        Upgrade.Cost cost = u.cost(next);
        var inv = p.getInventory();
        for (Upgrade.Part part : parts(cost)) {
            if (inv.countItem(part.item()) < part.count()) {
                return DomainResult.fail("missing_items");
            }
        }
        if (!s.pay(d.owner, cents(cost), "upgrade", p.getGameProfile().getName())) {
            return DomainResult.fail(d.owner.crew() ? "vault_poor" : "too_poor");
        }
        for (Upgrade.Part part : parts(cost)) {
            ContainerHelper.clearOrCountMatchingItems(inv, i -> i.is(part.item()), part.count(), false);
        }
        p.inventoryMenu.broadcastChanges();
        d.upgrades.put(u, next);
        s.note(d, p, "land_upgrade", "@domain.ui.up." + u.id(), next);
        if (u == Upgrade.ANCHOR) {
            // utile tout de suite : les chunks les plus proches de la Balise, que l'on change ensuite sur la carte
            long b = d.beaconChunk();
            d.chunks().stream().filter(c -> !d.anchored.contains(c)).sorted(Comparator.comparingLong(c -> distance(c, b)))
                    .limit(Math.max(0, s.loadable(d) - d.anchored.size())).toList().forEach(d.anchored::add);
        } else if (u == Upgrade.VEIL) {
            d.veiled.addAll(d.chunks());
        }
        s.changed(d, DomainEvent.Kind.CHANGED);
        return DomainResult.ok("upgraded");
    }

    private static long distance(long a, long b) {
        long dx = net.minecraft.world.level.ChunkPos.getX(a) - net.minecraft.world.level.ChunkPos.getX(b);
        long dz = net.minecraft.world.level.ChunkPos.getZ(a) - net.minecraft.world.level.ChunkPos.getZ(b);
        return dx * dx + dz * dz;
    }

    /** Choisit les chunks du Voile ou de l'Ancrage : ceux déjà choisis sont retirés, les autres ajoutés. */
    public static DomainResult toggle(DomainService s, ServerPlayer p, Domain d, Upgrade u, Collection<Long> chunks) {
        DomainResult no = s.refusal(p, d);
        if (no != null) {
            return no;
        }
        Set<Long> marked = u == Upgrade.VEIL ? d.veiled : u == Upgrade.ANCHOR ? d.anchored : null;
        if (marked == null || d.level(u) == 0 || chunks.isEmpty() || !d.chunks().containsAll(chunks)) {
            return DomainResult.fail("bad_selection");
        }
        for (long c : chunks) {
            if (!marked.remove(c)) {
                if (u == Upgrade.ANCHOR && marked.size() >= s.loadable(d)) {
                    s.changed(d, DomainEvent.Kind.CHANGED);
                    return DomainResult.fail("too_many_loaded", s.loadable(d));
                }
                marked.add(c);
            }
        }
        s.changed(d, DomainEvent.Kind.CHANGED);
        return DomainResult.ok("saved");
    }

    public static DomainResult welcome(DomainService s, ServerPlayer p, Domain d, String text) {
        DomainResult no = s.refusal(p, d);
        if (no != null) {
            return no;
        }
        if (d.level(Upgrade.THRESHOLD) == 0) {
            return DomainResult.fail("bad_selection");
        }
        String clean = text.replaceAll("[\\p{Cntrl}§]", "").strip();
        d.welcome = clean.substring(0, Math.min(WELCOME_MAX, clean.length()));
        s.changed(d, DomainEvent.Kind.CHANGED);
        return DomainResult.ok("saved");
    }

    /** Le point d'arrivée est là où se tient le joueur. */
    public static DomainResult arrival(DomainService s, ServerPlayer p, Domain d) {
        DomainResult no = s.refusal(p, d);
        if (no != null) {
            return no;
        }
        if (d.level(Upgrade.THRESHOLD) == 0) {
            return DomainResult.fail("bad_selection");
        }
        if (DomainIndex.at(p.level().dimension(), p.blockPosition()) != d || !RtpService.isSafe(p.serverLevel(), p.blockPosition())) {
            return DomainResult.fail("bad_arrival");
        }
        d.arrival = p.blockPosition().immutable();
        s.changed(d, DomainEvent.Kind.CHANGED);
        return DomainResult.ok("arrival_set");
    }

    /** Domaines où ce joueur peut arriver : le Seuil est posé, et on l'y a autorisé. */
    public static List<Domain> visitable(DomainService s, ServerPlayer p) {
        long now = DomainService.now();
        return s.all().stream().filter(d -> d.arrival != null && d.active(Upgrade.THRESHOLD) > 0
                && (DomainAccess.relation(d, p.getUUID()) != Relation.STRANGER || d.grants.containsKey(p.getUUID())
                && (d.grants.get(p.getUUID()).until() == 0 || d.grants.get(p.getUUID()).until() > now))).toList();
    }

    /** Un nom par Domaine où l'on peut aller : le sien, sinon celui de son propriétaire, numéroté s'il revient. */
    public static Map<String, Domain> names(List<Domain> domains) {
        Map<String, Domain> m = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (Domain d : domains) {
            String base = d.name.isEmpty() ? d.ownerName : d.name, free = base;
            for (int i = 2; m.containsKey(free); i++) {
                free = base + " " + i;
            }
            m.put(free, d);
        }
        return m;
    }

    public static DomainResult visit(DomainService s, ServerPlayer p, String name) {
        List<Domain> open = visitable(s, p);
        Domain d = names(open).get(name.strip());
        if (d == null) { // le nom du propriétaire marche toujours
            d = open.stream().filter(x -> x.ownerName.equalsIgnoreCase(name.strip())).findFirst().orElse(null);
        }
        ServerLevel level = d == null ? null : p.server.getLevel(d.dim);
        if (level == null) {
            return DomainResult.fail("not_invited");
        }
        BlockPos at = d.arrival;
        level.getChunkAt(at);
        if (!RtpService.isSafe(level, at)) {
            return DomainResult.fail("no_exit");
        }
        return TeleportService.start(p, new TeleportTarget(d.dim, Vec3.atBottomCenterOf(at), p.getYRot(), 0), "domain_visit", true)
                ? DomainResult.ok("visiting", d.name.isEmpty() ? d.ownerName : d.name) : DomainResult.fail("no_exit");
    }
}
