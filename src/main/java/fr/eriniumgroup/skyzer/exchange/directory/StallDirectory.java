package fr.eriniumgroup.skyzer.exchange.directory;

import fr.eriniumgroup.skyzer.core.persistence.SkyzerData;
import fr.eriniumgroup.skyzer.exchange.stall.OfferMode;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Annuaire global des Étals (§9.2). */
public final class StallDirectory extends SavedData {

    private final Map<String, DirectoryEntry> entries = new LinkedHashMap<>();

    public static StallDirectory get(MinecraftServer server) {
        return SkyzerData.get(server, "skyzer_beyond_exchange_directory", StallDirectory::load, StallDirectory::new);
    }

    private static String key(String dimId, BlockPos pos) {
        return dimId + "|" + pos.asLong();
    }

    public void put(DirectoryEntry e) {
        entries.put(key(e.dimId(), e.pos()), e);
        setDirty();
    }

    public void remove(String dimId, BlockPos pos) {
        if (entries.remove(key(dimId, pos)) != null) {
            setDirty();
        }
    }

    public Optional<DirectoryEntry> get(String dimId, BlockPos pos) {
        return Optional.ofNullable(entries.get(key(dimId, pos)));
    }

    public List<DirectoryEntry> all() {
        return List.copyOf(entries.values());
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        for (DirectoryEntry e : entries.values()) {
            CompoundTag c = new CompoundTag();
            c.putString("Dim", e.dimId());
            c.putLong("Pos", e.pos().asLong());
            c.putUUID("Owner", e.owner());
            c.putString("OwnerName", e.ownerName());
            c.putString("Name", e.stallName());
            c.putLong("Updated", e.updatedAt());
            ListTag listings = new ListTag();
            for (DirectoryEntry.Listing l : e.listings()) {
                CompoundTag t = new CompoundTag();
                t.putString("Item", l.itemId());
                t.putString("Key", l.itemName());
                t.putInt("Lot", l.lotSize());
                t.putLong("Price", l.pricePerLotCents());
                t.putString("Mode", l.mode().name());
                t.putLong("Stock", l.stockLots());
                listings.add(t);
            }
            c.put("Listings", listings);
            list.add(c);
        }
        tag.put("Stalls", list);
        return tag;
    }

    public static StallDirectory load(CompoundTag tag) {
        StallDirectory d = new StallDirectory();
        for (Tag t : tag.getList("Stalls", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            List<DirectoryEntry.Listing> listings = new ArrayList<>();
            for (Tag lt : c.getList("Listings", Tag.TAG_COMPOUND)) {
                CompoundTag l = (CompoundTag) lt;
                listings.add(new DirectoryEntry.Listing(l.getString("Item"), l.getString("Key"), l.getInt("Lot"),
                        l.getLong("Price"), "BUY".equals(l.getString("Mode")) ? OfferMode.BUY : OfferMode.SELL,
                        l.getLong("Stock")));
            }
            BlockPos pos = BlockPos.of(c.getLong("Pos"));
            d.entries.put(key(c.getString("Dim"), pos), new DirectoryEntry(c.getString("Dim"), pos, c.getUUID("Owner"),
                    c.getString("OwnerName"), c.getString("Name"), listings, c.getLong("Updated")));
        }
        return d;
    }
}
