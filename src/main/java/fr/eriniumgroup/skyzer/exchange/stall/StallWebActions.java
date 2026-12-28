package fr.eriniumgroup.skyzer.exchange.stall;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import fr.eriniumgroup.skyzer.chronicles.objective.QuestEvent;
import fr.eriniumgroup.skyzer.chronicles.tracking.QuestEvents;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.economy.EconomyService;
import fr.eriniumgroup.skyzer.economy.Money;
import fr.eriniumgroup.skyzer.exchange.ExchangeConfig;
import fr.eriniumgroup.skyzer.exchange.common.ExchangeDelivery;
import fr.eriniumgroup.skyzer.exchange.common.ExchangeMath;
import fr.eriniumgroup.skyzer.exchange.common.ItemMatcher;
import fr.eriniumgroup.skyzer.protection.Ownership;
import fr.eriniumgroup.skyzer.web.WebActionRouter;
import fr.eriniumgroup.skyzer.web.WebJson;
import fr.eriniumgroup.skyzer.web.WebNet;
import fr.eriniumgroup.skyzer.web.WebSessions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalLong;

/** Écran {@code stall} : vue du visiteur et vue du propriétaire. La position vient de la session, jamais de la page. */
public final class StallWebActions {

    public static final String SCREEN = "stall";
    /** Au-delà, un modèle à données exactes rendrait l'état de la page trop gros. */
    private static final int MAX_TAG_CHARS = 4096;

    private StallWebActions() {}

    public static void register() {
        WebActionRouter.register(SCREEN, "rename", (p, in) -> manage(p).ifPresent(be -> rename(p, be, in)));
        WebActionRouter.register(SCREEN, "link", (p, in) -> manage(p).ifPresent(be -> link(p, be, in)));
        WebActionRouter.register(SCREEN, "add_offer", (p, in) -> manage(p).ifPresent(be -> addOffer(p, be, in)));
        WebActionRouter.register(SCREEN, "remove_offer", (p, in) -> manage(p).ifPresent(be -> removeOffer(p, be, in)));
        WebActionRouter.register(SCREEN, "budget", (p, in) -> manage(p).ifPresent(be -> budget(p, be, in)));
        WebActionRouter.register(SCREEN, "buy", (p, in) -> at(p).ifPresent(be -> deal(p, be, in, false)));
        WebActionRouter.register(SCREEN, "sell", (p, in) -> at(p).ifPresent(be -> deal(p, be, in, true)));
        WebActionRouter.register(SCREEN, "refresh", (p, in) -> at(p).ifPresent(be -> push(p, be, null)));
    }

    public static void open(ServerPlayer p, StallBlockEntity be) {
        WebNet.open(p, SCREEN, state(p, be, null), be.getBlockPos());
    }

    private static Optional<StallBlockEntity> at(ServerPlayer p) {
        Optional<BlockPos> pos = WebSessions.pos(p);
        if (pos.isEmpty() || !Guard.realPlayer(p) || !Guard.near(p, p.level().dimension(), pos.get(), 8.0)) {
            return Optional.empty();
        }
        return p.level().getBlockEntity(pos.get()) instanceof StallBlockEntity be ? Optional.of(be) : Optional.empty();
    }

    private static Optional<StallBlockEntity> manage(ServerPlayer p) {
        return at(p).filter(be -> Ownership.canManage(p, be));
    }

    private static void push(ServerPlayer p, StallBlockEntity be, String message) {
        WebNet.push(p, SCREEN, state(p, be, message));
    }

    private static String str(JsonObject in, String key, int max) {
        if (!(in.get(key) instanceof JsonPrimitive v) || !v.isString() || v.getAsString().length() > max) {
            return "";
        }
        return v.getAsString();
    }

    private static long num(JsonObject in, String key) {
        return in.get(key) instanceof JsonPrimitive v && v.isNumber() ? v.getAsLong() : -1;
    }

    private static int integer(JsonObject in, String key) {
        long n = num(in, key);
        return n < Integer.MIN_VALUE || n > Integer.MAX_VALUE ? -1 : (int) n;
    }

    private static void rename(ServerPlayer p, StallBlockEntity be, JsonObject in) {
        if (!(in.get("name") instanceof JsonPrimitive v) || !v.isString()) {
            return;
        }
        String name = v.getAsString().replace("§", "").strip();
        if (!name.isEmpty() && !Guard.shortString(name, ExchangeConfig.stallNameMax())) {
            push(p, be, "invalid_name");
            return;
        }
        be.rename(name);
        push(p, be, null);
    }

    /** Budget de rachat par jour ; vide : sans limite. */
    private static void budget(ServerPlayer p, StallBlockEntity be, JsonObject in) {
        String text = str(in, "budget", 32).strip();
        var cents = text.isEmpty() ? OptionalLong.of(0) : Money.parse(text);
        if (cents.isEmpty() || cents.getAsLong() < 0) {
            push(p, be, "invalid_price");
            return;
        }
        be.budget(cents.getAsLong());
        push(p, be, null);
    }

    private static void link(ServerPlayer p, StallBlockEntity be, JsonObject in) {
        Direction face = Direction.byName(str(in, "face", 8));
        if (face != null) {
            be.link(face);
            push(p, be, null);
        }
    }

    private static void addOffer(ServerPlayer p, StallBlockEntity be, JsonObject in) {
        if (be.offers().size() >= ExchangeConfig.stallMaxOffers()) {
            push(p, be, "too_many");
            return;
        }
        // Le modèle vient de la main ou du stockage lié, jamais d'un objet envoyé par la page.
        ItemStack source = ItemStack.EMPTY;
        if (str(in, "source", 8).equals("hand")) {
            source = p.getMainHandItem();
        } else {
            IItemHandler h = be.linkedHandler().orElse(null);
            int slot = integer(in, "slot");
            if (h != null && slot >= 0 && slot < h.getSlots()) {
                source = h.getStackInSlot(slot);
            }
        }
        if (source.isEmpty()) {
            push(p, be, "no_item");
            return;
        }
        boolean matchNbt = in.get("matchNbt") instanceof JsonPrimitive b && b.isBoolean() && b.getAsBoolean();
        if (!matchNbt && ItemMatcher.needsExact(source.getItem())) {
            push(p, be, "needs_exact");
            return;
        }
        ItemStack template = ItemMatcher.template(source, matchNbt);
        if (template.hasTag() && template.getTag().toString().length() > MAX_TAG_CHARS) {
            push(p, be, "too_complex");
            return;
        }
        int lot = integer(in, "lotSize");
        var price = Money.parse(str(in, "price", 32));
        if (!Guard.between(lot, 1, ExchangeConfig.stallMaxLot())) {
            push(p, be, "invalid_lot");
            return;
        }
        if (price.isEmpty() || !Guard.between(price.getAsLong(), 1, ExchangeConfig.maxUnitPrice())) {
            push(p, be, "invalid_price");
            return;
        }
        OfferMode mode = str(in, "mode", 8).equals("buy") ? OfferMode.BUY : OfferMode.SELL;
        int max = in.has("max") && mode == OfferMode.BUY ? integer(in, "max") : StallOffer.NO_LIMIT;
        if (max != StallOffer.NO_LIMIT && max < lot) {
            push(p, be, "invalid_max");
            return;
        }
        be.addOffer(new StallOffer(template, matchNbt, lot, price.getAsLong(), mode, max, 0, 0));
        QuestEvents.fire(p, QuestEvent.STALL_OPENED);
        push(p, be, null);
    }

    private static void removeOffer(ServerPlayer p, StallBlockEntity be, JsonObject in) {
        int index = integer(in, "index");
        if (num(in, "rev") != be.revision() || index < 0 || index >= be.offers().size()) {
            push(p, be, "changed");
            return;
        }
        be.removeOffer(index);
        push(p, be, null);
    }

    private static void deal(ServerPlayer p, StallBlockEntity be, JsonObject in, boolean sell) {
        int index = integer(in, "index"), lots = integer(in, "lots");
        long rev = num(in, "rev");
        StallTrading.Result r = sell ? StallTrading.sell(p, be, index, lots, rev) : StallTrading.buy(p, be, index, lots, rev);
        push(p, be, r == StallTrading.Result.OK ? (sell ? "sold" : "bought") : r.name().toLowerCase(Locale.ROOT));
    }

    public static JsonObject state(ServerPlayer p, StallBlockEntity be, String message) {
        boolean manage = Ownership.canManage(p, be);
        EconomyService eco = EconomyService.get(p.server);
        JsonObject o = new JsonObject();
        o.addProperty("rev", be.revision());
        o.addProperty("manage", manage);
        o.addProperty("nameValue", be.name());
        o.add("name", WebJson.text(Component.literal(be.name())));
        o.add("owner", WebJson.text(Component.literal(be.ownerName())));
        o.addProperty("balance", Money.format(eco.balance(p.getUUID()), Money.locale(p)));
        o.addProperty("balanceCents", eco.balance(p.getUUID()));
        o.addProperty("connected", be.linkedHandler().isPresent());
        o.addProperty("maxLots", ExchangeConfig.stallMaxLots());
        JsonArray offers = new JsonArray();
        for (int i = 0; i < be.offers().size(); i++) {
            offers.add(offer(p, be, i, eco, manage));
        }
        o.add("offers", offers);
        if (manage) {
            JsonArray faces = new JsonArray();
            for (Direction d : Direction.values()) {
                JsonObject f = new JsonObject();
                f.addProperty("face", d.getSerializedName());
                f.addProperty("ok", be.handlerAt(d).isPresent());
                f.addProperty("on", d == be.linkFace());
                faces.add(f);
            }
            o.add("faces", faces);
            if (!p.getMainHandItem().isEmpty()) {
                o.add("hand", WebJson.item(p.getMainHandItem()));
            }
            o.add("storage", storage(be));
            o.addProperty("maxLot", ExchangeConfig.stallMaxLot());
            o.addProperty("budgetCents", be.budget());
            o.addProperty("spentCents", be.spentToday());
            JsonArray deals = new JsonArray();
            for (StallDeal d : be.deals()) {
                JsonObject j = new JsonObject();
                j.addProperty("minutes", Math.max(0, (System.currentTimeMillis() - d.at()) / 60_000));
                j.add("who", WebJson.text(Component.literal(d.visitor())));
                ResourceLocation id = ResourceLocation.tryParse(d.item());
                Item item = id == null ? Items.AIR : ForgeRegistries.ITEMS.getValue(id);
                j.add("item", WebJson.item(new ItemStack(item == null || item == Items.AIR ? Items.BARRIER : item)));
                j.addProperty("n", d.items());
                j.addProperty("cents", d.cents());
                deals.add(j);
            }
            o.add("deals", deals);
        }
        if (message != null) {
            JsonObject m = new JsonObject();
            m.addProperty("key", "skyzer_beyond.exchange.stall.msg." + message);
            o.add("message", m);
        }
        return o;
    }

    private static JsonObject offer(ServerPlayer p, StallBlockEntity be, int index, EconomyService eco, boolean manage) {
        StallOffer offer = be.offers().get(index);
        JsonObject j = new JsonObject();
        j.addProperty("index", index);
        j.add("item", WebJson.item(offer.template()));
        j.addProperty("matchNbt", offer.matchNbt());
        j.addProperty("lot", offer.lotSize());
        j.addProperty("priceText", Money.format(offer.pricePerLotCents(), Money.locale(p)));
        j.addProperty("priceCents", offer.pricePerLotCents());
        j.addProperty("mode", offer.mode().name().toLowerCase(Locale.ROOT));
        if (manage) {
            j.addProperty("doneItems", offer.doneItems());
            j.addProperty("doneCents", offer.doneCents());
        }
        if (offer.mode() == OfferMode.SELL) {
            j.addProperty("lots", ExchangeMath.lotsAvailable(be.stockOf(offer), offer.lotSize()));
        } else {
            long budget = be.budgetLeft() / offer.pricePerLotCents();
            int wanted = offer.lotsWanted();
            j.addProperty("lots", (int) Math.min(Math.min(budget, wanted), be.spaceLotsOf(offer, ExchangeConfig.stallMaxLots())));
            if (wanted < 1 || budget < 1) {
                j.addProperty("stop", wanted < 1 ? "enough" : "budget_out");
            }
            if (offer.left() != StallOffer.NO_LIMIT) {
                j.addProperty("left", offer.left());
            }
            // Disponibilité seulement : le solde du propriétaire n'est jamais envoyé.
            j.addProperty("funds", be.owner() != null && eco.balance(be.owner()) >= offer.pricePerLotCents());
            j.addProperty("have", ExchangeDelivery.countMatching(p.getInventory(), offer.template(), offer.matchNbt()));
        }
        return j;
    }

    /** Objets distincts du stockage lié (27 au plus), pour créer une offre. */
    private static JsonArray storage(StallBlockEntity be) {
        JsonArray out = new JsonArray();
        IItemHandler h = be.linkedHandler().orElse(null);
        if (h == null) {
            return out;
        }
        List<ItemStack> seen = new ArrayList<>();
        for (int i = 0; i < h.getSlots() && seen.size() < 27; i++) {
            ItemStack s = h.getStackInSlot(i);
            if (s.isEmpty() || seen.stream().anyMatch(x -> ItemStack.isSameItemSameTags(x, s))
                    || s.hasTag() && s.getTag().toString().length() > MAX_TAG_CHARS) {
                continue;
            }
            seen.add(s.copyWithCount(1));
            JsonObject j = new JsonObject();
            j.addProperty("slot", i);
            j.add("item", WebJson.item(s.copyWithCount(1)));
            out.add(j);
        }
        return out;
    }
}
