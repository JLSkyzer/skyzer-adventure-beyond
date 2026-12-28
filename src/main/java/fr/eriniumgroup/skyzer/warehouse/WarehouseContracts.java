package fr.eriniumgroup.skyzer.warehouse;

import fr.eriniumgroup.skyzer.contracts.ContractService;
import fr.eriniumgroup.skyzer.contracts.model.Contract;
import fr.eriniumgroup.skyzer.contracts.model.ContractType;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.warehouse.craft.OutputBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseNet;
import fr.eriniumgroup.skyzer.warehouse.trip.Delivery;
import fr.eriniumgroup.skyzer.warehouse.trip.Trip;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Livrer un Contrat depuis l'Entrepôt (S12.3) : un Porteur apporte les objets au Terminal de dépôt, qui les remet. Tant qu'ils
 * ne sont pas remis, ils sont à leur place dans ce Terminal ; si le Contrat se termine avant, ils y restent.
 */
public final class WarehouseContracts {

    private static final int EVERY = 10;

    private final WarehouseService service;
    private final WarehouseData data;

    WarehouseContracts(WarehouseService service, WarehouseData data) {
        this.service = service;
        this.data = data;
    }

    private record Source(OutputBlockEntity output, ItemKey key, long free) {}

    /** Ce qui est déjà en route ou posé pour ce Contrat. */
    public long coming(UUID contract) {
        return service.trips().stream().filter(t -> contract.equals(t.contract)).flatMap(t -> t.stops.stream()).filter(s -> !s.take()).mapToLong(s -> s.count()).sum()
                + data.deliveries.stream().filter(d -> d.contract().equals(contract)).mapToLong(Delivery::count).sum();
    }

    /** Combien d'objets de ses Entrepôts chargés ce joueur peut envoyer à ce Contrat ; 0 si aucun Terminal de dépôt. */
    public long offer(ServerPlayer player, Contract c) {
        long missing = missing(c);
        Source s = missing <= 0 ? null : source(player, c);
        return s == null ? 0 : Math.min(missing, s.free());
    }

    private long missing(Contract c) {
        return c.completed || c.type != ContractType.DELIVERY ? 0 : c.required - c.progress - coming(c.id);
    }

    /** L'Entrepôt qui en a le plus. */
    @Nullable
    private Source source(ServerPlayer player, Contract c) {
        ResourceLocation id = ResourceLocation.tryParse(c.target);
        Item item = id == null ? null : BuiltInRegistries.ITEM.getOptional(id).orElse(null);
        if (item == null || !WarehouseConfig.enabled()) {
            return null;
        }
        Source best = null;
        for (WarehouseNet net : service.nets()) {
            OutputBlockEntity out = net.outputs.stream().filter(o -> !net.access(o.storeId()).isEmpty() && WarehouseAccess.may(player, o, WarehouseRight.TAKE)).findFirst().orElse(null);
            if (out == null || net.garages.isEmpty()) {
                continue;
            }
            Map<ItemKey, Long> promised = null;
            for (Map.Entry<ItemKey, Long> e : net.stock().entrySet()) {
                if (e.getKey().item() != item || !ContractService.deliverable(e.getKey().stack(1), c.target)) {
                    continue;
                }
                promised = promised == null ? service.promised(net) : promised;
                long free = e.getValue() - promised.getOrDefault(e.getKey(), 0L);
                if (free > 0 && (best == null || free > best.free())) {
                    best = new Source(out, e.getKey(), free);
                }
            }
        }
        return best;
    }

    /** Envoie un Porteur chercher ce qui manque. */
    public WarehouseService.Asked send(ServerPlayer player, UUID contract) {
        Contract c = ContractService.get(player.server).listOf(player.getUUID()).stream().filter(x -> x.id.equals(contract)).findFirst().orElse(null);
        long missing = c == null ? 0 : missing(c);
        Source s = missing <= 0 ? null : source(player, c);
        return s == null ? new WarehouseService.Asked(0, Texts.tr("warehouse.hub.none")) : service.contract(player, s.output(), contract, s.key(), Math.min(missing, s.free()));
    }

    /** Un Porteur vient de poser ces objets au Terminal de dépôt. */
    void landed(Trip t, UUID store, ItemKey key, long n) {
        if (t.contract != null && t.player != null) {
            data.deliveries.add(new Delivery(t.contract, t.player, store, key, n));
            data.setDirty();
        }
    }

    /** Remet ce qui est arrivé, dès que le joueur est là. */
    void tick(long now) {
        if (now % EVERY != 0 || data.deliveries.isEmpty()) {
            return;
        }
        for (Delivery d : List.copyOf(data.deliveries)) {
            ServerPlayer p = service.server().getPlayerList().getPlayer(d.player());
            if (p == null || !p.isAlive() || p.isSpectator() || !(service.store(d.store()) instanceof OutputBlockEntity out)) {
                continue; // absent, ou Terminal déchargé : les objets l'attendent
            }
            data.deliveries.remove(d);
            data.setDirty();
            long there = out.has(d.key(), d.count());
            long n = there <= 0 ? 0 : ContractService.get(p.server).credit(p, d.contract(), there);
            if (n > 0) {
                out.apply(data.ledger.begin(out.storeId(), d.key(), -n));
            }
        }
    }

    /** Ce Terminal de dépôt est cassé : ses objets sont tombés au sol. */
    void gone(UUID store) {
        if (data.deliveries.removeIf(d -> d.store().equals(store))) {
            data.setDirty();
        }
    }
}
