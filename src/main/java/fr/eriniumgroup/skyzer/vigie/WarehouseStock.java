package fr.eriniumgroup.skyzer.vigie;

import fr.eriniumgroup.skyzer.vigie.logic.Watch;
import fr.eriniumgroup.skyzer.vigie.logic.WatchedItem;
import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import fr.eriniumgroup.skyzer.warehouse.WarehouseConfig;
import fr.eriniumgroup.skyzer.warehouse.WarehouseService;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseNet;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;

/** Stock de l'Entrepôt auquel la Vigie touche, lu dans l'index que tient son réseau. */
final class WarehouseStock implements StockSource {

    private final VigieBlockEntity be;

    WarehouseStock(VigieBlockEntity be) {
        this.be = be;
    }

    @Nullable
    private WarehouseNet net() {
        return WarehouseConfig.enabled() && be.getLevel() instanceof ServerLevel l ? WarehouseService.get(l.getServer()).net(be) : null;
    }

    @Override
    public boolean online() {
        WarehouseNet net = net();
        return net != null && !net.racks.isEmpty();
    }

    @Override
    public boolean booting() {
        return WarehouseConfig.enabled() && net() == null;
    }

    /** Les Vigies d'un même Entrepôt lisent au même tick : les totaux ne sont refaits qu'une fois. */
    @Override
    public int phase() {
        WarehouseNet net = net();
        return net == null ? -1 : (int) (net.version & 0x7fffffff);
    }

    @Override
    public long count(WatchedItem w) {
        WarehouseNet net = net();
        Watch watch = Watch.of(w.item());
        if (watch != null) {
            return net == null ? 0 : switch (watch) {
                case FILL -> WarehouseService.fill(net);
                case ENERGY -> net.energyCapacity() == 0 ? 0 : 100 * net.energy() / net.energyCapacity();
                case STUCK -> WarehouseService.get(((ServerLevel) be.getLevel()).getServer()).stuck(net);
            };
        }
        Item item = ForgeRegistries.ITEMS.getValue(w.item());
        if (net == null || item == null || item == Items.AIR) {
            return 0;
        }
        if (!w.strict()) {
            return net.total(item);
        }
        ItemStack wanted = new ItemStack(item);
        wanted.setTag(w.nbt().filter(t -> !t.isEmpty()).map(CompoundTag::copy).orElse(null));
        return net.stock().getOrDefault(ItemKey.of(wanted), 0L);
    }

    @Override
    public List<StockEntry> contents(String filter, int page, int pageSize) {
        WarehouseNet net = net();
        return net == null ? List.of() : StockPaging.page(net.stock().entrySet().stream()
                .map(e -> new StockEntry(ForgeRegistries.ITEMS.getKey(e.getKey().item()), Optional.ofNullable(e.getKey().tag()), e.getValue())), filter, page, pageSize);
    }
}
