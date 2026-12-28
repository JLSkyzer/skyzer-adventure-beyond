package fr.eriniumgroup.skyzer.warehouse.panel;

import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import fr.eriniumgroup.skyzer.warehouse.WarehouseContent;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseNode;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.block.state.BlockState;

/** Panneau de gestion : il ne range rien, mais il tient le journal de l'Entrepôt (S7.1). */
public final class PanelBlockEntity extends WarehouseNode {

    private final History history = new History();
    private final Flow<ItemKey> flow = new Flow<>(System.currentTimeMillis());
    /** Change à chaque ligne : une page ouverte sait si elle doit se mettre à jour. */
    private long pages;
    /** Le propriétaire laisse un ordinateur relié lire le stock et commander à son nom. */
    private boolean computers;

    public PanelBlockEntity(BlockPos pos, BlockState state) {
        super(WarehouseContent.PANEL_BE.get(), pos, state);
    }

    public boolean computers() {
        return computers;
    }

    public void setComputers(boolean on) {
        computers = on;
        setChanged();
    }

    public History history() {
        return history;
    }

    public Flow<ItemKey> flow() {
        return flow;
    }

    public long pages() {
        return pages;
    }

    /** Quelqu'un a pris, posé ou reçu quelque chose. */
    public void note(String who, History.Act act, ItemKey key, long n) {
        history.add(System.currentTimeMillis(), who, act, key, n);
        pages++;
        setChanged();
    }

    /** Le stock a bougé. */
    public void moved(ItemKey key, long delta) {
        flow.add(key, delta, System.currentTimeMillis());
        pages++;
        setChanged();
    }

    @Override
    protected void saveContent(CompoundTag tag) {
        tag.putBoolean("Computers", computers);
        tag.put("History", history.save());
        CompoundTag f = new CompoundTag();
        f.putLong("Since", flow.since());
        f.putLong("Today", flow.today());
        ListTag l = new ListTag();
        for (ItemKey k : flow.keys()) {
            CompoundTag t = k.save(0);
            t.putLongArray("Days", flow.raw(k));
            l.add(t);
        }
        f.put("Moves", l);
        tag.put("Flow", f);
    }

    @Override
    protected void loadContent(CompoundTag tag) {
        computers = tag.getBoolean("Computers");
        history.load(tag.getList("History", Tag.TAG_COMPOUND));
        if (tag.contains("Flow")) {
            CompoundTag f = tag.getCompound("Flow");
            flow.restore(f.getLong("Since"), f.getLong("Today"));
            for (Tag x : f.getList("Moves", Tag.TAG_COMPOUND)) {
                ItemKey k = ItemKey.load((CompoundTag) x);
                if (k != null) {
                    flow.restore(k, ((CompoundTag) x).getLongArray("Days"));
                }
            }
        }
    }

    /** Le journal ne regarde que ceux qui ouvrent le Panneau. */
    @Override
    protected void saveClient(CompoundTag tag) {}
}
