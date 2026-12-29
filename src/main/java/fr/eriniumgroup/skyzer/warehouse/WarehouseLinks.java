package fr.eriniumgroup.skyzer.warehouse;

import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseNet;
import fr.eriniumgroup.skyzer.warehouse.rack.ShelfItem;
import fr.eriniumgroup.skyzer.warehouse.remote.ChipItem;
import fr.eriniumgroup.skyzer.warehouse.remote.Link;
import fr.eriniumgroup.skyzer.warehouse.remote.Memory;
import fr.eriniumgroup.skyzer.warehouse.remote.Pending;
import fr.eriniumgroup.skyzer.warehouse.remote.RegistrarBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.remote.RemoteBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.trip.Stop;
import fr.eriniumgroup.skyzer.warehouse.trip.Trip;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Stream;
import net.minecraft.Util;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** L'Entrepôt vu de loin (S9) : les puces, le dernier état connu, les demandes qui attendent son réveil et les envois. */
public final class WarehouseLinks {

    private static final int MAX_CHIPS = 32, MAX_PENDING = 32, MAX_ASLEEP = 512, SHIP_EVERY = 10, WAKE_EVERY = 20, REMEMBER_EVERY = 100, REPAY_EVERY = 100;
    /** Une demande que personne n'est revenu réveiller s'efface après une semaine. */
    private static final long PATIENCE = 7L * 24 * 3600 * 1000;

    private final MinecraftServer server;
    private final WarehouseService service;
    private final WarehouseData data;

    WarehouseLinks(MinecraftServer server, WarehouseService service, WarehouseData data) {
        this.server = server;
        this.service = service;
        this.data = data;
    }

    // --- puces ---

    /** Lie une puce de plus à ce Terminal ; {@code null} s'il en a déjà trop. */
    @Nullable
    public Link create(RegistrarBlockEntity at) {
        if (of(at.storeId()).size() >= MAX_CHIPS) {
            return null;
        }
        Link l = new Link(UUID.randomUUID(), at.storeId(), place(at), at.owner(), "", of(at.storeId()).size() % Link.COLORS.length);
        data.links.put(l.id(), l);
        data.setDirty();
        remember(at);
        return l;
    }

    public List<Link> of(UUID registrar) {
        return data.links.values().stream().filter(l -> l.store().equals(registrar)).toList();
    }

    /** Ce que désigne cette puce ; {@code null} si elle est vierge ou révoquée. */
    @Nullable
    public Link of(ItemStack chip) {
        UUID id = ChipItem.id(chip);
        return id == null ? null : data.links.get(id);
    }

    public void set(Link l) {
        if (data.links.replace(l.id(), l) != null) {
            data.setDirty();
        }
    }

    public void revoke(UUID id) {
        if (data.links.remove(id) != null) {
            data.setDirty();
        }
    }

    private static GlobalPos place(WarehouseBlockEntity be) {
        return GlobalPos.of(be.getLevel().dimension(), be.getBlockPos());
    }

    /** Une puce n'ajoute aucun droit : ceux du joueur là où est l'Entrepôt, relus à chaque fois, même s'il dort. */
    public boolean may(ServerPlayer p, Link l, WarehouseRight right) {
        ServerLevel level = server.getLevel(l.at().dimension());
        return level != null && WarehouseAccess.may(p, level, l.at().pos(), l.owner(), right);
    }

    /** Le Terminal de cette puce, si son Entrepôt travaille ; {@code null} s'il dort. */
    @Nullable
    public RegistrarBlockEntity awake(Link l) {
        RegistrarBlockEntity at = service.store(l.store()) instanceof RegistrarBlockEntity r ? r : null;
        WarehouseNet net = at == null ? null : service.net(at);
        return net == null || net.garages.isEmpty() && net.cut ? null : at;
    }

    // --- dernier état connu ---

    @Nullable
    public Memory memory(Link l) {
        return data.memories.get(l.store());
    }

    /** Un Entrepôt à moitié déchargé garde l'état d'avant : sinon ses racks endormis passeraient pour vides. */
    private void remember(RegistrarBlockEntity at) {
        WarehouseNet net = service.net(at);
        if (net == null || net.cut || net.garages.isEmpty()) {
            return;
        }
        Memory old = data.memories.put(at.storeId(), Memory.of(net.stock(), System.currentTimeMillis()));
        if (old == null || !old.stock().equals(data.memories.get(at.storeId()).stock())) {
            data.setDirty();
        }
    }

    // --- demandes ---

    public List<Pending> pending(UUID registrar) {
        return data.pending.stream().filter(x -> x.store().equals(registrar)).toList();
    }

    /** Annule une demande qui attend le réveil. */
    public boolean forget(UUID id, UUID player) {
        boolean done = data.pending.removeIf(x -> x.id().equals(id) && x.player().equals(player));
        if (done) {
            data.setDirty();
        }
        return done;
    }

    /** Fait venir {@code n} objets à ce Terminal distant, tout de suite ou au réveil de l'Entrepôt. */
    public WarehouseService.Asked fetch(ServerPlayer p, RemoteBlockEntity to, Link l, ItemKey key, long n) {
        RegistrarBlockEntity at = awake(l);
        return at == null ? later(p, l, key, n, to.storeId()) : service.send(p.getUUID(), p.getGameProfile().getName(), at, to.storeId(), key, n);
    }

    /** Garde une demande jusqu'au réveil. */
    public WarehouseService.Asked later(ServerPlayer p, Link l, ItemKey key, long n, @Nullable UUID remote) {
        List<Pending> all = pending(l.store());
        if (all.size() >= MAX_ASLEEP || all.stream().filter(x -> x.player().equals(p.getUUID())).count() >= MAX_PENDING) {
            return new WarehouseService.Asked(0, Texts.tr("warehouse.away.many"));
        }
        data.pending.add(new Pending(UUID.randomUUID(), l.store(), p.getUUID(), p.getGameProfile().getName(), key, n, remote, System.currentTimeMillis()));
        data.setDirty();
        return new WarehouseService.Asked(n, Texts.tr("warehouse.away.later"));
    }

    /** Un Terminal distant connu, et sa puce : les envois l'attendent, même quand il dort. */
    void known(RemoteBlockEntity be) {
        UUID chip = Objects.requireNonNullElse(ChipItem.id(be.chip().getStackInSlot(0)), Util.NIL_UUID);
        if (!chip.equals(data.remotes.put(be.storeId(), chip))) {
            data.setDirty();
        }
    }

    /** Ce bloc n'existe plus. Un autre Terminal d'enregistrement du même Entrepôt reprend ses puces. */
    void gone(WarehouseBlockEntity be) {
        if (be instanceof RemoteBlockEntity) {
            data.remotes.remove(be.storeId());
            data.pending.removeIf(x -> be.storeId().equals(x.remote()));
            data.setDirty();
        } else if (be instanceof RegistrarBlockEntity) {
            WarehouseNet net = service.net(be);
            RegistrarBlockEntity next = net == null ? null : net.registrars.stream().filter(r -> r != be && !r.isRemoved()).findFirst().orElse(null);
            if (next == null) {
                data.links.values().removeIf(l -> l.store().equals(be.storeId()));
                data.pending.removeIf(x -> x.store().equals(be.storeId()));
            } else {
                data.links.replaceAll((id, l) -> l.store().equals(be.storeId()) ? l.movedTo(next.storeId(), place(next), next.owner()) : l);
                data.pending.replaceAll(x -> x.store().equals(be.storeId()) ? x.movedTo(next.storeId()) : x);
            }
            data.memories.remove(be.storeId());
            data.setDirty();
        }
    }

    // --- battement ---

    void tick(long now, List<WarehouseNet> nets, Stream<WarehouseBlockEntity> loaded) {
        if (now % REMEMBER_EVERY == 0) {
            nets.stream().flatMap(n -> n.registrars.stream()).filter(r -> !of(r.storeId()).isEmpty()).forEach(this::remember);
        }
        if (now % WAKE_EVERY == 0 && !data.pending.isEmpty()) {
            wake(nets);
        }
        if (now % SHIP_EVERY == 0) {
            List<RemoteBlockEntity> remotes = loaded.filter(RemoteBlockEntity.class::isInstance).map(RemoteBlockEntity.class::cast).toList();
            remotes.forEach(r -> {
                known(r);
                r.setHold(RemoteBlockEntity.Hold.NONE);
            });
            if (now % REPAY_EVERY == 0) {
                remotes.forEach(this::repay);
            }
            nets.stream().flatMap(n -> n.registrars.stream()).toList().forEach(this::depart);
            remotes.forEach(r -> collect(r, now));
        }
    }

    /** L'Entrepôt entier est réveillé : ses demandes partent, si leur auteur est là et y a toujours droit. */
    private void wake(List<WarehouseNet> nets) {
        long old = System.currentTimeMillis() - PATIENCE;
        for (Pending x : List.copyOf(data.pending)) {
            if (x.at() < old) {
                data.pending.remove(x);
                data.setDirty();
                service.alert(x.player(), false, Texts.tr("warehouse.away.expired"), Texts.tr("warehouse.alert.items", x.count(), x.key().stack(1).getHoverName()), x.key().stack(1));
            }
        }
        for (WarehouseNet net : nets) {
            if (net.cut || net.garages.isEmpty()) {
                continue;
            }
            for (RegistrarBlockEntity at : net.registrars) {
                for (Pending x : pending(at.storeId())) {
                    ServerPlayer p = server.getPlayerList().getPlayer(x.player());
                    if (p == null) {
                        continue;
                    }
                    boolean may = WarehouseAccess.may(p, at, x.remote() == null ? WarehouseRight.CRAFT : WarehouseRight.TAKE);
                    if (may && (x.remote() == null ? service.busy(x.player()) : net.access(at.storeId()).isEmpty() || at.departureRoom(x.key(), 1, service.coming(at.storeId())) <= 0)) {
                        continue; // pas encore son tour
                    }
                    data.pending.remove(x);
                    data.setDirty();
                    if (!may) {
                        continue;
                    }
                    if (x.remote() != null) {
                        told(x, service.send(x.player(), x.name(), at, x.remote(), x.key(), x.count()));
                    } else {
                        service.make(x.player(), x.name(), at, x.key(), x.count()).thenAccept(a -> told(x, a));
                    }
                }
            }
        }
    }

    private void told(Pending x, WarehouseService.Asked a) {
        service.alert(x.player(), a.count() > 0, Texts.tr(a.count() > 0 ? "warehouse.away.woke" : "warehouse.alert.blocked"), a.message(), x.key().stack(1));
    }

    /** Du quai vers les Terminaux distants : une pile part entière, payée, ou ne part pas. */
    private void depart(RegistrarBlockEntity at) {
        at.departures((id, stack) -> {
            RemoteBlockEntity to = service.store(id) instanceof RemoteBlockEntity r ? r : null;
            Link l = data.links.get(data.remotes.get(id));
            if (l == null || !l.store().equals(at.storeId())) {
                at.release(id); // cassé, ou sa puce n'est plus d'ici, même s'il dort
                return;
            }
            if (to == null) {
                return; // il dort : l'objet l'attend ici
            }
            ItemKey key = ItemKey.of(stack);
            at.deliverTo(id);
            long real = stack.getCount() - Math.min(stack.getCount(), to.owed(key)); // ce qu'il doit s'efface en arrivant
            if (ready(to, at, key, real, to.room(key, real))) {
                move(at, to, key, stack.getCount());
            }
        });
    }

    /** Une coupure a mis des objets en double ici : aucun robot n'y vient, autant d'objets des racks font donc le voyage et s'effacent. */
    private void repay(RemoteBlockEntity r) {
        Link l = r.debts().isEmpty() ? null : of(r.chip().getStackInSlot(0));
        RegistrarBlockEntity at = l == null ? null : awake(l);
        if (at == null) {
            return;
        }
        r.debts().forEach((key, due) -> {
            long[] left = {due - service.trips().stream().filter(t -> r.storeId().equals(t.remote)).flatMap(t -> t.stops.stream())
                    .filter(s -> !s.take() && s.key().equals(key)).mapToLong(Stop::count).sum()};
            at.departures((id, s) -> left[0] -= id.equals(r.storeId()) && key.matches(s) ? s.getCount() : 0);
            if (left[0] > 0) {
                service.send(null, "", at, r.storeId(), key, left[0]);
            }
        });
    }

    /** Du Terminal distant vers le quai, une fois que le joueur a fini d'y poser ses objets. */
    private void collect(RemoteBlockEntity from, long now) {
        Link l = of(from.chip().getStackInSlot(0));
        RegistrarBlockEntity at = l == null || !from.settled(now) ? null : awake(l);
        if (at == null) {
            return;
        }
        for (int i = 0; i < RemoteBlockEntity.SLOTS; i++) {
            ItemStack s = from.in().getStackInSlot(i);
            if (!s.isEmpty() && !ShelfItem.hasContent(s)) {
                ItemKey key = ItemKey.of(s);
                int n = s.getCount();
                at.deliverTo(null);
                if (ready(from, at, key, n, at.arrivalRoom(key, n))) {
                    move(from, at, key, n);
                }
            }
        }
    }

    /** Le Terminal distant peut-il payer, et y a-t-il la place ? Sinon il dit pourquoi. */
    private static boolean ready(RemoteBlockEntity remote, RegistrarBlockEntity at, ItemKey key, long n, long room) {
        remote.setFar(!Objects.equals(remote.getLevel().dimension(), at.getLevel().dimension()));
        RemoteBlockEntity.Hold why = room < n ? RemoteBlockEntity.Hold.ROOM : remote.energy() < remote.cost(key, n) ? RemoteBlockEntity.Hold.ENERGY : RemoteBlockEntity.Hold.NONE;
        if (why != RemoteBlockEntity.Hold.NONE) {
            remote.setHold(why);
        }
        return why == RemoteBlockEntity.Hold.NONE;
    }

    /** Les deux moitiés sont notées au registre dans le même tick : une coupure garde les deux, ou aucune. */
    private void move(WarehouseBlockEntity from, WarehouseBlockEntity to, ItemKey key, long n) {
        from.apply(data.ledger.begin(from.storeId(), key, -n));
        to.apply(data.ledger.begin(to.storeId(), key, n));
        data.setDirty();
        for (WarehouseBlockEntity be : new WarehouseBlockEntity[] {from, to}) {
            ServerLevel level = (ServerLevel) be.getLevel();
            double x = be.getBlockPos().getX() + 0.5, y = be.getBlockPos().getY() + 1.1, z = be.getBlockPos().getZ() + 0.5;
            level.sendParticles(ParticleTypes.REVERSE_PORTAL, x, y, z, 24, 0.2, 0.3, 0.2, 0.05);
            level.playSound(null, x, y, z, WarehouseSounds.TELEPORT.get(), SoundSource.BLOCKS, 1F, 1F);
        }
    }

    /** Demandes de ce Terminal distant qu'un robot n'a pas encore finies ; un remboursement n'en est pas une. */
    public List<Trip> trips(UUID remote) {
        return service.trips().stream().filter(t -> remote.equals(t.remote) && t.wanted != null).toList();
    }
}
