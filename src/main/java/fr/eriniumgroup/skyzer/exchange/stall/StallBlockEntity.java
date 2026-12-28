package fr.eriniumgroup.skyzer.exchange.stall;

import fr.eriniumgroup.skyzer.exchange.ExchangeConfig;
import fr.eriniumgroup.skyzer.exchange.ExchangeContent;
import fr.eriniumgroup.skyzer.exchange.common.ExchangeMath;
import fr.eriniumgroup.skyzer.exchange.common.ItemMatcher;
import fr.eriniumgroup.skyzer.exchange.directory.DirectoryEntry;
import fr.eriniumgroup.skyzer.exchange.directory.StallDirectory;
import fr.eriniumgroup.skyzer.protection.OwnedBlockEntity;
import fr.eriniumgroup.skyzer.protection.zone.ZoneService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;

/** Un Étal : nom, face reliée au stockage, offres. Le stock est toujours lu dans le stockage, jamais gardé. */
public final class StallBlockEntity extends OwnedBlockEntity {

    private String name = "";
    /** {@code null} : l'arrière de l'Étal. */
    @Nullable
    private Direction linkFace;
    private final List<StallOffer> offers = new ArrayList<>();
    /** Version des offres : un achat demandé sur une autre version est refusé. Tirée au hasard à chaque chargement. */
    private long revision = ThreadLocalRandom.current().nextInt(1, 1 << 30);
    @Nullable
    private List<Long> published;
    private static final int MAX_DEALS = 50;
    private final List<StallDeal> deals = new ArrayList<>();
    /** -1 : le réglage du serveur. */
    private long budget = -1;
    private long spent, spentDay;

    public StallBlockEntity(BlockPos pos, BlockState state) {
        super(ExchangeContent.STALL_BE.get(), pos, state);
    }

    /** Ventes passées, la plus récente d'abord. */
    public List<StallDeal> deals() {
        return Collections.unmodifiableList(deals);
    }

    /** Dépense permise par jour pour les rachats, en centimes ; 0 = sans limite. */
    public long budget() {
        return budget < 0 ? ExchangeConfig.stallDailyBudget() : budget;
    }

    void budget(long cents) {
        budget = cents;
        setChanged();
    }

    public long spentToday() {
        return spentDay == LocalDate.now().toEpochDay() ? spent : 0;
    }

    /** Ce que les rachats peuvent encore coûter aujourd'hui. */
    long budgetLeft() {
        return budget() == 0 ? Long.MAX_VALUE : Math.max(0, budget() - spentToday());
    }

    /** Une vente vient de se faire ({@code items} négatif : un rachat). Les prix n'ont pas bougé : même version. */
    void dealt(int index, String visitor, long items, long cents) {
        StallOffer o = offers.get(index);
        offers.set(index, o.dealt(Math.abs(items), cents));
        if (items < 0) {
            spent = spentToday() + cents;
            spentDay = LocalDate.now().toEpochDay();
        }
        deals.add(0, new StallDeal(System.currentTimeMillis(), visitor,
                String.valueOf(ForgeRegistries.ITEMS.getKey(o.template().getItem())), items, cents));
        if (deals.size() > MAX_DEALS) {
            deals.remove(deals.size() - 1);
        }
        setChanged();
    }

    public String name() {
        return name;
    }

    public long revision() {
        return revision;
    }

    public List<StallOffer> offers() {
        return Collections.unmodifiableList(offers);
    }

    public void rename(String newName) {
        name = newName;
        changed();
    }

    public Direction linkFace() {
        return linkFace != null ? linkFace : getBlockState().getValue(StallBlock.FACING).getOpposite();
    }

    public void link(Direction face) {
        linkFace = face;
        changed();
    }

    public void addOffer(StallOffer offer) {
        offers.add(offer);
        changed();
    }

    public void removeOffer(int index) {
        offers.remove(index);
        changed();
    }

    /** Un nouveau propriétaire n'hérite de rien : ni nom, ni lien, ni offres (une offre de rachat le débiterait). */
    @Override
    public void setOwner(ServerPlayer p) {
        if (!Objects.equals(p.getUUID(), owner())) {
            name = "";
            linkFace = null;
            offers.clear();
            deals.clear();
            budget = -1;
            spent = 0;
        }
        super.setOwner(p);
        changed();
    }

    private void changed() {
        revision++;
        setChanged();
        publish();
    }

    /**
     * Stockage de la face donnée, sans jamais charger un chunk. Refusé s'il appartient à un autre joueur du mod, s'il est
     * dans un autre chunk (les protections de terrain sont par chunk : un Étal posé en bordure vendrait le coffre du
     * voisin) ou dans une zone protégée (le coffre du spawn, vu depuis juste à côté).
     */
    public Optional<IItemHandler> handlerAt(Direction face) {
        if (level == null) {
            return Optional.empty();
        }
        BlockPos at = worldPosition.relative(face);
        if ((at.getX() >> 4) != (worldPosition.getX() >> 4) || (at.getZ() >> 4) != (worldPosition.getZ() >> 4)
                || !level.isLoaded(at)
                || level instanceof ServerLevel sl && ZoneService.get(sl.getServer()).at(sl.dimension(), at).isPresent()) {
            return Optional.empty();
        }
        BlockEntity be = level.getBlockEntity(at);
        if (be == null || be instanceof OwnedBlockEntity o && !Objects.equals(o.owner(), owner())) {
            return Optional.empty();
        }
        return be.getCapability(ForgeCapabilities.ITEM_HANDLER, face.getOpposite()).resolve();
    }

    public Optional<IItemHandler> linkedHandler() {
        return handlerAt(linkFace());
    }

    /** Objets du stockage lié qui correspondent à l'offre. */
    public long stockOf(StallOffer offer) {
        Optional<IItemHandler> h = linkedHandler();
        if (h.isEmpty()) {
            return 0;
        }
        long n = 0;
        IItemHandler inv = h.get();
        for (int i = 0; i < inv.getSlots(); i++) {
            ItemStack s = inv.getStackInSlot(i);
            if (ItemMatcher.matches(offer.template(), offer.matchNbt(), s)) {
                n += s.getCount();
            }
        }
        return n;
    }

    /** Lots que le stockage peut encore recevoir (offre de rachat), plafonnés au maximum par vente. */
    public int spaceLotsOf(StallOffer offer, int maxLots) {
        Optional<IItemHandler> h = linkedHandler();
        if (h.isEmpty()) {
            return 0;
        }
        int wanted = (int) Math.min(Integer.MAX_VALUE, (long) offer.lotSize() * maxLots);
        ItemStack rest = ItemHandlerHelper.insertItemStacked(h.get(), offer.template().copyWithCount(wanted), true);
        return ExchangeMath.lotsAvailable(wanted - rest.getCount(), offer.lotSize());
    }

    /** Inscrit ou retire cet Étal de l'annuaire. */
    public void publish() {
        if (!(level instanceof ServerLevel sl) || isRemoved() || !sl.getServer().isSameThread()) {
            return;
        }
        StallDirectory directory = StallDirectory.get(sl.getServer());
        String dim = sl.dimension().location().toString();
        List<Long> stocks = stocks();
        published = stocks;
        if (owner() == null || offers.isEmpty()) {
            directory.remove(dim, worldPosition);
            return;
        }
        List<DirectoryEntry.Listing> listings = new ArrayList<>();
        for (int i = 0; i < offers.size(); i++) {
            StallOffer o = offers.get(i);
            listings.add(new DirectoryEntry.Listing(String.valueOf(ForgeRegistries.ITEMS.getKey(o.template().getItem())),
                    o.template().getDescriptionId(), o.lotSize(), o.pricePerLotCents(), o.mode(), stocks.get(i)));
        }
        directory.put(new DirectoryEntry(dim, worldPosition.immutable(), owner(), ownerName(), name, listings,
                System.currentTimeMillis()));
    }

    /** Lots en stock par offre de vente ; -1 pour un rachat. */
    private List<Long> stocks() {
        List<Long> out = new ArrayList<>();
        for (StallOffer o : offers) {
            out.add(o.mode() == OfferMode.SELL ? (long) ExchangeMath.lotsAvailable(stockOf(o), o.lotSize()) : -1L);
        }
        return out;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, StallBlockEntity be) {
        if ((level.getGameTime() + pos.asLong()) % 100 == 0 && !be.offers.isEmpty() && !be.stocks().equals(be.published)) {
            be.publish();
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putString("Name", name);
        if (linkFace != null) {
            tag.putString("LinkFace", linkFace.getSerializedName());
        }
        ListTag list = new ListTag();
        offers.forEach(o -> list.add(o.save()));
        tag.put("Offers", list);
        ListTag past = new ListTag();
        deals.forEach(d -> past.add(d.save()));
        tag.put("Deals", past);
        tag.putLong("Budget", budget);
        tag.putLong("Spent", spent);
        tag.putLong("SpentDay", spentDay);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        name = tag.getString("Name");
        linkFace = Direction.byName(tag.getString("LinkFace"));
        budget = tag.contains("Budget") ? tag.getLong("Budget") : -1;
        spent = tag.getLong("Spent");
        spentDay = tag.getLong("SpentDay");
        deals.clear();
        for (Tag t : tag.getList("Deals", Tag.TAG_COMPOUND)) {
            deals.add(StallDeal.load((CompoundTag) t));
        }
        offers.clear();
        for (Tag t : tag.getList("Offers", Tag.TAG_COMPOUND)) {
            StallOffer o = StallOffer.load((CompoundTag) t);
            if (o != null && offers.size() < 12) {
                offers.add(o);
            }
        }
    }
}
