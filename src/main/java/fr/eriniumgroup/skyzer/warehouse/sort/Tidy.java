package fr.eriniumgroup.skyzer.warehouse.sort;

import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseNet;
import fr.eriniumgroup.skyzer.warehouse.rack.RackBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.rack.RackStorage;
import fr.eriniumgroup.skyzer.warehouse.rack.Shelf;
import fr.eriniumgroup.skyzer.warehouse.rack.ShelfBlockEntity;
import fr.eriniumgroup.skyzer.warehouse.trip.Stop;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiPredicate;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.ToLongFunction;

/** Du vrai Entrepôt à la règle du tri : lit ses racks, donne une famille à chaque couloir, et rend une petite tournée. */
public final class Tidy {

    private static final Sorter<ItemKey> SORTER = new Sorter<>(Families::of, ItemKey::maxStack);

    private Tidy() {}

    /**
     * @param future contenu d'un bloc une fois arrivé ce qui est en route
     * @param busy   cet objet, dans ce bloc, est promis, attendu, ou déplacé depuis peu
     *               (un couloir qui a son ordre garde ce qu'il a : on l'a rempli exprès)
     * @param reach  ce robot s'occupe de ce bloc
     * @return arrêts de la tournée ; vide : tout est rangé
     */
    public static List<Stop> next(WarehouseNet net, Function<ShelfBlockEntity, Shelf<ItemKey>> future, BiPredicate<ShelfBlockEntity, ItemKey> busy,
                                  Predicate<ShelfBlockEntity> reach, ToLongFunction<Family> demand) {
        Map<UUID, Integer> aisles = net.aisles();
        List<ShelfBlockEntity> shelves = net.racks.stream().filter(r -> aisles.containsKey(r.storeId())).toList();
        List<Sorter.Slot<ItemKey>> slots = new ArrayList<>();
        Map<Integer, Family> current = new HashMap<>();
        Set<Integer> fixed = new HashSet<>();
        for (int i = 0; i < shelves.size(); i++) {
            ShelfBlockEntity r = shelves.get(i);
            int aisle = aisles.get(r.storeId());
            if (r.family() != null && (r.familyChosen() || !fixed.contains(aisle))) {
                current.put(aisle, r.family());
                if (r.familyChosen()) {
                    fixed.add(aisle);
                }
            }
            if (r instanceof RackBlockEntity && future.apply(r) instanceof RackStorage<ItemKey> s) {
                for (int k = 0; k < RackStorage.SLOTS; k++) {
                    ItemKey key = s.key(k);
                    slots.add(new Sorter.Slot<>(i, aisle, key, s.count(k), s.stacksPerSlot(), s.locked(k) || net.priority(r) != 0 || key != null && busy.test(r, key)));
                }
            }
        }
        Map<Family, List<Integer>> homes = SORTER.homes(slots, current, fixed, demand);
        net.homes = homes;
        Map<Integer, Family> now = new HashMap<>();
        homes.forEach((f, list) -> list.forEach(a -> now.putIfAbsent(a, f)));
        for (ShelfBlockEntity r : shelves) {
            int aisle = aisles.get(r.storeId());
            boolean chosen = fixed.contains(aisle);
            r.setFamily(chosen ? current.get(aisle) : now.get(aisle), chosen);
        }
        List<Sorter.Slot<ItemKey>> mine = slots.stream().filter(s -> reach.test(shelves.get(s.shelf()))).toList();
        List<Sorter.Move<ItemKey>> moves = special(mine, shelves, future, reach);
        if (moves.isEmpty()) {
            moves = SORTER.next(mine, homes);
        }
        List<Stop> out = new ArrayList<>();
        moves.forEach(m -> out.add(new Stop(shelves.get(m.from()).storeId(), m.key(), m.count(), true)));
        moves.forEach(m -> out.add(new Stop(shelves.get(m.to()).storeId(), m.key(), m.count(), false)));
        return out;
    }

    /** Ce qui a sa place dans un Casier ou un Rack compacteur quitte les racks ordinaires. */
    private static List<Sorter.Move<ItemKey>> special(List<Sorter.Slot<ItemKey>> slots, List<ShelfBlockEntity> shelves,
                                                      Function<ShelfBlockEntity, Shelf<ItemKey>> future, Predicate<ShelfBlockEntity> reach) {
        List<Integer> to = new ArrayList<>();
        for (int i = 0; i < shelves.size(); i++) {
            if (!(shelves.get(i) instanceof RackBlockEntity) && reach.test(shelves.get(i))) {
                to.add(i);
            }
        }
        if (to.isEmpty()) {
            return List.of();
        }
        for (Sorter.Slot<ItemKey> s : slots) {
            if (s.key() == null || s.count() == 0 || s.frozen()) {
                continue;
            }
            for (int i : to) {
                Shelf<ItemKey> into = future.apply(shelves.get(i));
                if (into.holds(s.key()) || into.wants(s.key())) {
                    long n = into.copy().insert(s.key(), s.count());
                    if (n > 0) {
                        return List.of(new Sorter.Move<>(s.shelf(), i, s.key(), n));
                    }
                }
            }
        }
        return List.of();
    }
}
