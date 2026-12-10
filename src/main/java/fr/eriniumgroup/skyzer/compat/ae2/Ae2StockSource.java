package fr.eriniumgroup.skyzer.compat.ae2;

import appeng.api.config.FuzzyMode;
import appeng.api.networking.IGrid;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.KeyCounter;
import fr.eriniumgroup.skyzer.vigie.StockEntry;
import fr.eriniumgroup.skyzer.vigie.StockPaging;
import fr.eriniumgroup.skyzer.vigie.StockSource;
import fr.eriniumgroup.skyzer.vigie.logic.WatchedItem;
import it.unimi.dsi.fastutil.objects.Object2LongMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Stock du réseau, lu dans l'inventaire en cache d'AE2 ({@code getCachedInventory} : recalculé au plus une fois par
 * tick et par réseau, d'où le même tick de lecture pour les Vigies d'un réseau, voir {@link #phase}).
 */
final class Ae2StockSource implements StockSource {

    /** Durée de vie de la liste du réseau : une recherche paginée ne le reparcourt pas à chaque page. */
    private static final long LIST_TTL_MS = 2_000;

    private final Ae2GridLink link;
    private List<StockEntry> listed = List.of();
    private IGrid listedGrid;
    private long listedAt;

    Ae2StockSource(Ae2GridLink link) {
        this.link = link;
    }

    @Override
    public boolean online() {
        return link.node().isActive() && link.readable();
    }

    @Override
    public boolean foreign() {
        return link.node().isActive() && !link.readable();
    }

    @Override
    public boolean booting() {
        return link.booting();
    }

    @Override
    public int phase() {
        IGrid grid = link.grid();
        return grid == null ? -1 : System.identityHashCode(grid) & 0x7fffffff;
    }

    /** Somme des variantes de l'objet ; en correspondance stricte, des seules variantes au même NBT. */
    @Override
    public long count(WatchedItem w) {
        IGrid grid = link.grid();
        Item item = ForgeRegistries.ITEMS.getValue(w.item());
        if (grid == null || item == null || item == Items.AIR || !link.readable()) {
            return 0;
        }
        KeyCounter inventory = grid.getStorageService().getCachedInventory();
        CompoundTag wanted = normalize(w.nbt().orElse(null));
        long sum = 0;
        for (Object2LongMap.Entry<AEKey> e : inventory.findFuzzy(AEItemKey.of(item), FuzzyMode.IGNORE_ALL)) {
            if (e.getKey() instanceof AEItemKey key && key.getItem() == item
                    && (!w.strict() || Objects.equals(normalize(key.getTag()), wanted))) {
                sum += Math.max(0, e.getLongValue());
                if (sum < 0) {
                    return Long.MAX_VALUE;
                }
            }
        }
        return sum;
    }

    private static CompoundTag normalize(CompoundTag tag) {
        return tag == null || tag.isEmpty() ? null : tag;
    }

    @Override
    public List<StockEntry> contents(String filter, int page, int pageSize) {
        IGrid grid = link.grid();
        if (grid == null || !link.readable()) {
            return List.of();
        }
        long now = System.currentTimeMillis();
        if (grid != listedGrid || now - listedAt > LIST_TTL_MS) {
            listed = list(grid);
            listedGrid = grid;
            listedAt = now;
        }
        return StockPaging.page(listed.stream(), filter, page, pageSize);
    }

    private static List<StockEntry> list(IGrid grid) {
        List<StockEntry> all = new ArrayList<>();
        for (Object2LongMap.Entry<AEKey> e : grid.getStorageService().getCachedInventory()) {
            if (e.getKey() instanceof AEItemKey key && e.getLongValue() > 0) {
                ResourceLocation id = ForgeRegistries.ITEMS.getKey(key.getItem());
                if (id != null) {
                    all.add(new StockEntry(id, Optional.ofNullable(key.getTag()), e.getLongValue()));
                }
            }
        }
        return all;
    }
}
