package fr.eriniumgroup.skyzer.messenger.auto;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.economy.EconomyService;
import fr.eriniumgroup.skyzer.messenger.MessengerConfig;
import fr.eriniumgroup.skyzer.messenger.MessengerService;
import fr.eriniumgroup.skyzer.messenger.ShipResult;
import fr.eriniumgroup.skyzer.messenger.TerminalKind;
import fr.eriniumgroup.skyzer.shop.SaleResult;
import fr.eriniumgroup.skyzer.shop.ShopService;
import fr.eriniumgroup.skyzer.shop.catalog.Article;
import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;

/**
 * Terminal d'expédition automatique : rassemble ce que le Comptoir rachète (son tampon, rempli par câble, puis l'inventaire
 * voisin choisi) et envoie un Messager quand le seuil est atteint. Le port est payé au départ, la vente à l'arrivée.
 */
public final class AutoShippingTerminalBlockEntity extends AbstractAutoTerminalBlockEntity {

    /** Au-delà de ce nombre, une case désigne l'inventaire voisin. */
    private static final int NEIGHBOR = 1000;

    private AutoShippingSettings settings = AutoShippingSettings.DEFAULT;
    private long lastSaleCents;
    /** Au dernier relevé, la limite de vente du jour a retenu des objets. */
    private boolean limited;

    public AutoShippingTerminalBlockEntity(BlockPos pos, BlockState state) {
        super(AutoContent.SHIPPING_BE.get(), pos, state);
    }

    @Override
    public TerminalKind kind() {
        return TerminalKind.AUTO_SHIPPING;
    }

    @Override
    protected boolean acceptsFromPlayer(ItemStack stack) {
        if (!(level instanceof ServerLevel sl)) {
            return true; // côté client : le serveur décide
        }
        return sellable(sl, stack);
    }

    /** Racheté <b>à ce propriétaire</b> : un article à réputation non atteinte serait refusé à l'arrivée, sans fin. */
    private boolean sellable(ServerLevel sl, ItemStack stack) {
        return ShopService.get(sl.getServer()).buybackFor(owner(), stack).isPresent();
    }

    public AutoShippingSettings settings() {
        return settings;
    }

    @Override
    public boolean allowComputer() {
        return settings.allowComputer();
    }

    /** Montant de la dernière vente arrivée au Comptoir, en centimes. */
    public long lastSaleCents() {
        return lastSaleCents;
    }

    public void onSale(SaleResult r) {
        lastSaleCents = r.creditedCents();
        setChanged();
    }

    @Override
    protected void resetForNewOwner() {
        super.resetForNewOwner();
        settings = AutoShippingSettings.DEFAULT;
        lastSaleCents = 0;
    }

    /** Même règle que le terminal d'achat : seul le propriétaire change l'autorisation donnée aux ordinateurs. */
    public boolean applySettings(ServerPlayer actor, AutoShippingSettings s) {
        if (!canManage(actor) || s == null || !s.valid()) {
            return false;
        }
        boolean allow = actor.getUUID().equals(owner()) ? s.allowComputer() : settings.allowComputer();
        settings = new AutoShippingSettings(s.mode(), s.threshold(), s.inputFace(), allow);
        if (level instanceof ServerLevel sl) {
            service(sl).resume(terminalId()); // enregistrer les réglages relance un terminal suspendu
        }
        setChanged();
        return true;
    }

    @Override
    public void step() {
        if (!(level instanceof ServerLevel sl) || owner() == null || !MessengerConfig.enabled()) {
            return;
        }
        MessengerService svc = service(sl);
        if (svc.suspended(terminalId())) {
            setStatus(AutoStatus.SUSPENDED);
            return;
        }
        List<AutoLogic.Stock> stocks = candidates(sl);
        if (stocks.isEmpty()) {
            setStatus(!svc.statusOf(terminalId(), sl.getGameTime()).isEmpty() ? AutoStatus.IN_FLIGHT : limited ? AutoStatus.DAILY_LIMIT : AutoStatus.IDLE);
            return;
        }
        List<AutoLogic.Stock> pick = AutoLogic.pickShipment(settings.mode(), settings.threshold(), stocks, capacity(svc));
        if (pick.isEmpty()) {
            setStatus(AutoStatus.BELOW_THRESHOLD);
            return;
        }
        if (!messengerFree(svc)) {
            setStatus(AutoStatus.IN_FLIGHT);
            return;
        }
        send(sl, svc, pick, "auto");
    }

    /** Expédition immédiate de tout ce qui tient en un voyage, sans regarder le seuil (ordinateur). */
    public ShipResult shipNow(String source) {
        if (!(level instanceof ServerLevel sl) || owner() == null) {
            return new ShipResult(false, "", 0, Component.translatable("skyzer_beyond.messenger.error.disabled"));
        }
        MessengerService svc = service(sl);
        if (svc.suspended(terminalId())) {
            return fail(AutoStatus.SUSPENDED);
        }
        List<AutoLogic.Stock> pick = AutoLogic.pickShipment(ShippingMode.ASAP, 1, candidates(sl), capacity(svc));
        if (pick.isEmpty() && limited) {
            return fail(AutoStatus.DAILY_LIMIT);
        }
        if (pick.isEmpty()) {
            return new ShipResult(false, "", 0, Component.translatable("skyzer_beyond.messenger.error.nothing_to_ship"));
        }
        if (!messengerFree(svc)) {
            setStatus(AutoStatus.IN_FLIGHT);
            return new ShipResult(false, "", 0, Component.translatable(AutoStatus.IN_FLIGHT.key()));
        }
        return send(sl, svc, pick, source);
    }

    private int capacity(MessengerService svc) {
        return svc.caps(terminalId()).cargoStacks() * 64;
    }

    /** Ce qui est vendable : le tampon d'abord, puis l'inventaire voisin (compté sans rien retirer). */
    private List<AutoLogic.Stock> candidates(ServerLevel sl) {
        List<AutoLogic.Stock> out = new ArrayList<>();
        ShopService shop = ShopService.get(sl.getServer());
        Map<String, Integer> left = new HashMap<>(); // ce qui part déjà compte dans la limite du jour
        for (ItemStack st : service(sl).beingSold(owner())) {
            shop.buybackFor(owner(), st).ifPresent(a -> left.merge(a.id(), -st.getCount(), Integer::sum));
        }
        limited = false;
        collect(shop, buffer(), 0, out, left);
        neighbor(settings.inputFace()).ifPresent(h -> collect(shop, h, NEIGHBOR, out, left));
        return out;
    }

    private void collect(ShopService shop, IItemHandler h, int base, List<AutoLogic.Stock> out, Map<String, Integer> left) {
        for (int i = 0; i < h.getSlots(); i++) {
            ItemStack st = h.getStackInSlot(i);
            Article a = st.isEmpty() ? null : shop.buybackFor(owner(), st).orElse(null);
            if (a == null) {
                continue;
            }
            int n = h.extractItem(i, st.getCount(), true).getCount();
            OptionalInt today = shop.sellLeft(owner(), a);
            if (today.isPresent()) {
                int room = Math.max(0, today.getAsInt() + left.getOrDefault(a.id(), 0));
                limited |= n > room;
                n = Math.min(n, room);
                left.merge(a.id(), -n, Integer::sum);
            }
            if (n > 0) {
                String key = BuiltInRegistries.ITEM.getKey(st.getItem()) + (st.getTag() == null ? "" : st.getTag().toString());
                out.add(new AutoLogic.Stock(key, base + i, n, st.getMaxStackSize()));
            }
        }
    }

    private ShipResult send(ServerLevel sl, MessengerService svc, List<AutoLogic.Stock> pick, String source) {
        long fee = svc.quoteFee(terminalId());
        if (fee < 0) {
            return fail(AutoStatus.NO_COMPTOIR);
        }
        int perTrip = MessengerConfig.autoEnergyPerTrip();
        if (energy().getEnergyStored() < perTrip) {
            return fail(AutoStatus.NO_ENERGY);
        }
        if (EconomyService.get(sl.getServer()).balance(owner()) < fee) {
            return fail(AutoStatus.INSUFFICIENT_FUNDS);
        }
        if (ShopService.get(sl.getServer()).estimate(owner(), seen(pick), sl.getServer().overworld().getGameTime()).creditedCents() <= fee) {
            return fail(AutoStatus.BELOW_COST);
        }
        List<ItemStack> own = new ArrayList<>();
        List<ItemStack> goods = extract(pick, own);
        ShipResult r = svc.ship(terminalId(), owner(), goods);
        if (!r.ok()) {
            putBack(sl, goods);
            setStatus(AutoStatus.ORDER_REFUSED);
            return r;
        }
        svc.moved(this, own, -1);
        energy().tryConsume(perTrip);
        SkyzerBeyond.LOGGER.debug("[skyzer_beyond] automatic shipment ({}): {}", source, r.orderId());
        setStatus(AutoStatus.IN_FLIGHT);
        return r;
    }

    private ShipResult fail(AutoStatus s) {
        setStatus(s);
        return new ShipResult(false, "", 0, Component.translatable(s.key()));
    }

    /** Copies de ce qui partirait. */
    private List<ItemStack> seen(List<AutoLogic.Stock> pick) {
        IItemHandler next = neighbor(settings.inputFace()).orElse(null);
        List<ItemStack> goods = new ArrayList<>();
        for (AutoLogic.Stock s : pick) {
            IItemHandler from = s.slot() >= NEIGHBOR ? next : buffer();
            if (from != null) {
                goods.add(from.getStackInSlot(s.slot() >= NEIGHBOR ? s.slot() - NEIGHBOR : s.slot()).copyWithCount(s.count()));
            }
        }
        return goods;
    }

    /** L'inventaire voisin est-il enregistré avec ce terminal (même chunk) ? */
    private boolean neighborSavedWithUs() {
        return new ChunkPos(worldPosition).equals(new ChunkPos(worldPosition.relative(settings.inputFace())));
    }

    @Override
    public long removeGoods(ItemKey key, long n) {
        long left = super.removeGoods(key, n);
        IItemHandler next = left > 0 && neighborSavedWithUs() ? neighbor(settings.inputFace()).orElse(null) : null;
        return next == null ? left : removeFrom(next, key, left);
    }

    /**
     * Retire réellement les quantités choisies et les regroupe en piles pleines.
     *
     * @param own reçoit une copie de ce qui a été enregistré avec ce terminal (voir {@link MessengerService#moved})
     */
    private List<ItemStack> extract(List<AutoLogic.Stock> pick, List<ItemStack> own) {
        IItemHandler next = neighbor(settings.inputFace()).orElse(null);
        List<ItemStack> goods = new ArrayList<>();
        for (AutoLogic.Stock s : pick) {
            IItemHandler from = s.slot() >= NEIGHBOR ? next : buffer();
            int slot = s.slot() >= NEIGHBOR ? s.slot() - NEIGHBOR : s.slot();
            if (from == null) {
                continue;
            }
            ItemStack got = from.extractItem(slot, s.count(), false);
            if (from != next || neighborSavedWithUs()) {
                own.add(got.copy());
            }
            for (ItemStack g : goods) {
                if (!got.isEmpty() && ItemHandlerHelper.canItemStacksStack(g, got)) {
                    int n = Math.min(got.getCount(), g.getMaxStackSize() - g.getCount());
                    g.grow(n);
                    got.shrink(n);
                }
            }
            if (!got.isEmpty()) {
                goods.add(got.copy());
            }
        }
        return goods;
    }

    /** Expédition refusée après retrait : les objets reviennent au tampon, puis au voisin, sinon tombent au pied du bloc. */
    private void putBack(ServerLevel sl, List<ItemStack> goods) {
        IItemHandler next = neighbor(settings.inputFace()).orElse(null);
        for (ItemStack st : goods) {
            ItemStack rest = insertDelivery(st);
            if (!rest.isEmpty() && next != null) {
                rest = ItemHandlerHelper.insertItem(next, rest, false);
            }
            if (!rest.isEmpty()) {
                Containers.dropItemStack(sl, worldPosition.getX(), worldPosition.getY() + 1, worldPosition.getZ(), rest);
            }
        }
    }

    @Override
    protected IItemHandler exposedBuffer() {
        return new OneWayItems(buffer(), true);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        AutoShippingSettings.CODEC.encodeStart(NbtOps.INSTANCE, settings).result().ifPresent(t -> tag.put("Settings", t));
        tag.putLong("LastSale", lastSaleCents);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains("Settings")) {
            AutoShippingSettings.CODEC.parse(NbtOps.INSTANCE, tag.get("Settings"))
                    .resultOrPartial(e -> SkyzerBeyond.LOGGER.warn("[skyzer_beyond] unreadable terminal settings: {}", e))
                    .ifPresent(s -> settings = s);
        }
        lastSaleCents = tag.getLong("LastSale");
    }
}
