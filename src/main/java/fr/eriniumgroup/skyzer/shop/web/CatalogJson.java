package fr.eriniumgroup.skyzer.shop.web;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import fr.eriniumgroup.skyzer.shop.OrderLine;
import fr.eriniumgroup.skyzer.shop.OrderRecord;
import fr.eriniumgroup.skyzer.shop.ShopService;
import fr.eriniumgroup.skyzer.shop.Trend;
import fr.eriniumgroup.skyzer.shop.catalog.Article;
import fr.eriniumgroup.skyzer.shop.catalog.CatalogPage;
import fr.eriniumgroup.skyzer.web.WebJson;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.Locale;
import java.util.OptionalLong;
import java.util.UUID;

/**
 * JSON du catalogue pour les pages (Comptoir, terminaux). Rien de confidentiel ni de décisionnel : prix et stocks sont
 * ceux du serveur ; objets et textes sont des valeurs {@code $item} / {@code $text} résolues par le client.
 */
public final class CatalogJson {

    private CatalogJson() {}

    /** L'objet d'un article (avec son NBT), ou une barrière si l'objet n'existe plus au registre. */
    public static ItemStack stack(Article a) {
        Item item = BuiltInRegistries.ITEM.get(a.item());
        ItemStack st = new ItemStack(item == Items.AIR ? Items.BARRIER : item);
        a.nbt().ifPresent(t -> st.setTag(t.copy()));
        return st;
    }

    public static ItemStack stack(ResourceLocation id) {
        Item item = BuiltInRegistries.ITEM.get(id);
        return new ItemStack(item == Items.AIR ? Items.BARRIER : item);
    }

    static String trendName(Trend t) {
        return t.name().toLowerCase(Locale.ROOT);
    }

    /** Une page d'articles : cartes (voir {@link #card}) et pagination. */
    public static JsonObject page(CatalogPage page, ShopService s, UUID viewer, String locale, long nowTick, OptionalLong fee) {
        JsonArray items = new JsonArray();
        for (Article a : page.items()) {
            items.add(card(a, s, viewer, locale, nowTick));
        }
        JsonObject o = new JsonObject();
        o.add("items", items);
        o.addProperty("page", page.page());
        o.addProperty("pages", page.pages());
        o.addProperty("total", page.total());
        if (fee.isPresent()) {
            o.addProperty("fee", fee.getAsLong());
        }
        return o;
    }

    /** Carte de la liste : {@code id, name, item, buy?, base?, buyTrend?, sell?, stock?, trend, limitLeft?} ;
     * {@code buy} = prix du prochain objet, {@code base} = prix habituel, seulement s'il est dépassé. */
    public static JsonObject card(Article a, ShopService s, UUID viewer, String locale, long nowTick) {
        JsonObject o = new JsonObject();
        o.addProperty("id", a.id());
        o.addProperty("name", a.name().resolve(locale));
        o.add("item", WebJson.item(stack(a)));
        if (a.buyPrice().isPresent()) {
            long buy = s.buyUnitPrice(a, nowTick);
            o.addProperty("buy", buy);
            o.addProperty("buyTrend", trendName(s.buyTrend(a, nowTick)));
            if (buy > a.buyPrice().getAsLong()) {
                o.addProperty("base", a.buyPrice().getAsLong());
            }
        }
        if (a.sellable()) {
            o.addProperty("sell", s.buybackUnitPrice(a, nowTick));
        }
        OptionalLong stock = s.remainingStock(a);
        if (stock.isPresent()) {
            o.addProperty("stock", stock.getAsLong());
        }
        o.addProperty("trend", trendName(s.trend(a, nowTick)));
        s.dailyLeft(viewer, a).ifPresent(n -> o.addProperty("limitLeft", n));
        return o;
    }

    /**
     * Fiche produit : la carte plus description, réputation requise ({@code repOrder}, {@code repTier}, {@code repOk})
     * et frais de port ({@code fee}, absent au Comptoir).
     */
    public static JsonObject product(Article a, ShopService s, UUID viewer, String locale, long nowTick, OptionalLong fee) {
        JsonObject o = card(a, s, viewer, locale, nowTick);
        o.addProperty("desc", a.description().resolve(locale));
        a.dailyLimit().ifPresent(n -> o.addProperty("limit", n));
        a.reputation().ifPresent(r -> {
            o.addProperty("repOrder", r.order().id());
            o.addProperty("repTier", r.tier());
            o.addProperty("repOk", s.visibleTo(viewer, a));
        });
        if (fee.isPresent()) {
            o.addProperty("fee", fee.getAsLong());
        }
        return o;
    }

    /** Ligne d'une commande : article, objet, quantité, montant en centimes. */
    public static JsonObject orderLine(OrderLine l, ShopService s, String locale) {
        JsonObject o = new JsonObject();
        o.addProperty("id", l.articleId());
        o.addProperty("name", s.catalog().article(l.articleId()).map(a -> a.name().resolve(locale)).orElse(""));
        o.add("item", WebJson.item(stack(l.item())));
        o.addProperty("count", l.count());
        o.addProperty("cents", l.cents());
        return o;
    }

    public static JsonObject order(OrderRecord r, ShopService s, String locale) {
        JsonObject o = new JsonObject();
        o.addProperty("id", r.id());
        o.addProperty("at", r.epochMillis());
        o.addProperty("channel", r.channel().name().toLowerCase(Locale.ROOT));
        o.addProperty("sale", r.sale());
        o.addProperty("status", r.status().name().toLowerCase(Locale.ROOT));
        o.addProperty("total", r.totalCents());
        o.addProperty("fee", r.feeCents());
        JsonArray lines = new JsonArray();
        for (OrderLine l : r.lines()) {
            lines.add(orderLine(l, s, locale));
        }
        o.add("lines", lines);
        return o;
    }
}
