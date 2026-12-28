package fr.eriniumgroup.skyzer.warehouse.net;

import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import fr.eriniumgroup.skyzer.warehouse.rack.DropItem;
import fr.eriniumgroup.skyzer.warehouse.rack.RackStorage;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraftforge.items.ItemStackHandler;

/** Un bac qui reçoit aussi des fluides, à part de ses cases : quatre au plus, seize seaux de chacun. */
public class WetBin extends ItemStackHandler {

    /** Un fluide compte comme une case pleine d'un seul objet. */
    public static final int STACK = 4 * DropItem.PILE;

    private RackStorage<ItemKey> drops = empty();

    public WetBin(int slots) {
        super(slots);
    }

    private static RackStorage<ItemKey> empty() {
        return new RackStorage<>(STACK / DropItem.PILE, k -> DropItem.PILE);
    }

    /** Taille d'une pile, objet ou fluide, dans un tel bac. */
    public static int stackOf(ItemKey key) {
        return DropItem.is(key) ? STACK : key.maxStack();
    }

    RackStorage<ItemKey> drops() {
        return drops;
    }

    void dropsChanged() {
        onContentsChanged(-1);
    }

    @Override
    public CompoundTag serializeNBT() {
        CompoundTag t = super.serializeNBT();
        ListTag l = new ListTag();
        drops.each((k, n) -> l.add(k.save(n)));
        if (!l.isEmpty()) {
            t.put("Drops", l);
        }
        return t;
    }

    @Override
    public void deserializeNBT(CompoundTag tag) {
        super.deserializeNBT(tag);
        drops = empty();
        for (Tag t : tag.getList("Drops", Tag.TAG_COMPOUND)) {
            ItemKey k = ItemKey.load((CompoundTag) t);
            if (k != null) {
                drops.insert(k, ((CompoundTag) t).getLong("Count"));
            }
        }
    }
}
