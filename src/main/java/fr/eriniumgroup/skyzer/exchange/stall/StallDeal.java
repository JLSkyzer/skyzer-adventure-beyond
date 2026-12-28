package fr.eriniumgroup.skyzer.exchange.stall;

import net.minecraft.nbt.CompoundTag;

/** Une vente passée à l'Étal ({@code items} négatif : un rachat). */
public record StallDeal(long at, String visitor, String item, long items, long cents) {

    CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putLong("At", at);
        t.putString("Who", visitor);
        t.putString("Item", item);
        t.putLong("N", items);
        t.putLong("Cents", cents);
        return t;
    }

    static StallDeal load(CompoundTag t) {
        return new StallDeal(t.getLong("At"), t.getString("Who"), t.getString("Item"), t.getLong("N"), t.getLong("Cents"));
    }
}
