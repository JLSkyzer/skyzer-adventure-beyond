package fr.eriniumgroup.skyzer.exchange.find;

import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.economy.Money;
import fr.eriniumgroup.skyzer.exchange.ExchangeConfig;
import fr.eriniumgroup.skyzer.exchange.stall.OfferMode;
import fr.eriniumgroup.skyzer.exchange.directory.DirectoryEntry;
import fr.eriniumgroup.skyzer.exchange.directory.StallDirectory;
import fr.eriniumgroup.skyzer.exchange.order.OrderData;
import fr.eriniumgroup.skyzer.shop.ShopService;
import fr.eriniumgroup.skyzer.shop.catalog.Article;
import fr.eriniumgroup.skyzer.warehouse.WarehouseService;
import fr.eriniumgroup.skyzer.warehouse.panel.PanelHandlers;
import fr.eriniumgroup.skyzer.warehouse.remote.TabletItem;
import fr.eriniumgroup.skyzer.web.WebActionRouter;
import fr.eriniumgroup.skyzer.web.WebJson;
import fr.eriniumgroup.skyzer.web.WebNet;
import fr.eriniumgroup.skyzer.web.WebProtocol;
import fr.eriniumgroup.skyzer.web.WebScreens;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.List;
import java.util.Optional;

/** « Où le trouver » : un objet, et ce qu'en disent le Comptoir, les Étals, les Achats et l'Entrepôt. Lecture seule. */
public final class FindScreen {

    public static final String SCREEN = "find";

    private FindScreen() {}

    public static void declare() {
        WebScreens.declare("find", "skyzer_beyond.exchange.find.", "skyzer_beyond.book.tab.");
        WebActionRouter.registerOpen(SCREEN, (p, in) -> {
            Item item = item(in);
            if (Guard.realPlayer(p) && item != null) {
                JsonObject o = state(p, item);
                if (in.get("from") instanceof JsonPrimitive f && f.isString() && WebProtocol.validScreen(f.getAsString())) {
                    o.addProperty("from", f.getAsString());
                }
                WebNet.open(p, SCREEN, o, null);
            }
        });
        WebActionRouter.register(SCREEN, "warehouse", (p, in) -> {
            Item item = item(in);
            if (Guard.realPlayer(p) && item != null && !TabletItem.held(p).isEmpty()) {
                PanelHandlers.openTablet(p, new ItemStack(item));
            }
        });
    }

    /** Objet nommé par {@code item}, ou {@code null}. */
    private static Item item(JsonObject in) {
        ResourceLocation id = in.get("item") instanceof JsonPrimitive v && v.isString() && v.getAsString().length() <= 128 ? ResourceLocation.tryParse(v.getAsString()) : null;
        Item item = id == null ? null : ForgeRegistries.ITEMS.getValue(id);
        return item == Items.AIR ? null : item;
    }

    /** Ajoute à l'état d'un écran l'objet sur lequel on l'ouvre, s'il y en a un. */
    public static JsonObject look(JsonObject state, JsonObject in) {
        Item item = item(in);
        if (item != null) {
            state.add("look", WebJson.item(new ItemStack(item)));
        }
        return state;
    }

    public static JsonObject state(ServerPlayer p, Item item) {
        String id = String.valueOf(ForgeRegistries.ITEMS.getKey(item));
        JsonObject o = new JsonObject();
        o.add("item", WebJson.item(new ItemStack(item)));
        if (ExchangeConfig.enabled()) {
            o.add("stalls", stalls(p, id));
            o.addProperty("wanted", OrderData.get(p.server).all().stream().filter(b -> b.expiresAt() > System.currentTimeMillis() && b.template().is(item)).mapToLong(b -> b.remaining()).sum());
        }
        shop(p, id).ifPresent(s -> o.add("shop", s));
        o.addProperty("stored", WarehouseService.get(p.server).mine(p, item));
        o.addProperty("tablet", !TabletItem.held(p).isEmpty());
        return o;
    }

    private static Optional<JsonObject> shop(ServerPlayer p, String id) {
        ShopService shop = ShopService.get(p.server);
        List<Article> all = shop.catalog().articles().stream().filter(a -> a.item().toString().equals(id) && a.nbt().isEmpty() && shop.visibleTo(p.getUUID(), a)).toList();
        JsonObject o = new JsonObject();
        all.stream().filter(Article::buyable).mapToLong(a -> shop.buyUnitPrice(a, p.server.overworld().getGameTime())).min().ifPresent(c -> o.addProperty("buy", c));
        all.stream().filter(a -> a.sellPrice().isPresent()).mapToLong(a -> shop.buybackUnitPrice(a, p.server.overworld().getGameTime())).max().ifPresent(c -> o.addProperty("sell", c));
        return o.size() == 0 ? Optional.empty() : Optional.of(o);
    }

    /** Ventes en stock, et la moins chère à l'unité. */
    private static JsonObject stalls(ServerPlayer p, String id) {
        int count = 0;
        double best = Double.MAX_VALUE;
        JsonObject o = new JsonObject();
        for (DirectoryEntry e : StallDirectory.get(p.server).all()) {
            for (DirectoryEntry.Listing l : e.listings()) {
                if (!l.itemId().equals(id) || l.mode() == OfferMode.BUY || l.stockLots() == 0) {
                    continue;
                }
                count++;
                double each = (double) l.pricePerLotCents() / Math.max(1, l.lotSize());
                if (each < best) {
                    best = each;
                    o.addProperty("priceText", Money.format(Math.round(each), Money.locale(p)));
                    o.add("owner", WebJson.text(net.minecraft.network.chat.Component.literal(e.ownerName())));
                }
            }
        }
        o.addProperty("count", count);
        return o;
    }
}
