package fr.eriniumgroup.skyzer.warehouse;

import net.minecraft.nbt.CompoundTag;

import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;

/** Un joueur de la liste blanche d'un propriétaire sans Équipage (S11). */
public record Guest(UUID id, String name, Set<WarehouseRight> rights) {

    /** Un joueur ajouté voit, dépose et prend. */
    public static final Set<WarehouseRight> START = Set.of(WarehouseRight.SEE, WarehouseRight.DEPOSIT, WarehouseRight.TAKE);

    public Guest {
        rights = Set.copyOf(rights);
    }

    /** « Voir » est compris dans les autres : sans page ouverte, aucun ne sert. */
    public boolean has(WarehouseRight r) {
        return r == WarehouseRight.SEE || rights.contains(r);
    }

    public Guest with(WarehouseRight r, boolean on) {
        Set<WarehouseRight> s = EnumSet.of(WarehouseRight.SEE);
        s.addAll(rights);
        if (on) {
            s.add(r);
        } else if (r != WarehouseRight.SEE) {
            s.remove(r);
        }
        return new Guest(id, name, s);
    }

    CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putUUID("Id", id);
        t.putString("Name", name);
        rights.forEach(r -> t.putBoolean(r.id(), true));
        return t;
    }

    static Guest load(CompoundTag t) {
        Set<WarehouseRight> s = EnumSet.noneOf(WarehouseRight.class);
        for (WarehouseRight r : WarehouseRight.values()) {
            if (t.getBoolean(r.id())) {
                s.add(r);
            }
        }
        return new Guest(t.getUUID("Id"), t.getString("Name"), s);
    }
}
