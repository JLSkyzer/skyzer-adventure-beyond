package fr.eriniumgroup.skyzer.exchange.directory;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import fr.eriniumgroup.skyzer.domain.web.PlotJson;
import fr.eriniumgroup.skyzer.chronicles.book.BookTabs;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.economy.Money;
import fr.eriniumgroup.skyzer.exchange.ExchangeConfig;
import fr.eriniumgroup.skyzer.exchange.find.FindScreen;
import fr.eriniumgroup.skyzer.exchange.stall.OfferMode;
import fr.eriniumgroup.skyzer.web.WebActionRouter;
import fr.eriniumgroup.skyzer.web.WebJson;
import fr.eriniumgroup.skyzer.web.WebNet;
import net.minecraft.core.BlockPos;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.HashSet;
import java.util.Set;
import java.util.TreeSet;

/** Écran {@code etals} : lecture seule, aucun achat à distance (§3.2). */
public final class DirectoryWebActions {

    public static final String SCREEN = "etals";

    private DirectoryWebActions() {}

    public static void register() {
        WebActionRouter.registerOpen(SCREEN, DirectoryWebActions::open);
        WebActionRouter.register(SCREEN, "search", (p, in) -> {
            if (Guard.realPlayer(p)) {
                WebNet.push(p, SCREEN, BookTabs.decorate(p, SCREEN, state(p, in)));
            }
        });
    }

    public static void open(ServerPlayer p) {
        open(p, new JsonObject());
    }

    /** {@code item} : identifiant d'un objet, l'annuaire s'ouvre sur ses ventes. */
    private static void open(ServerPlayer p, JsonObject in) {
        if (Guard.realPlayer(p) && ExchangeConfig.enabled()) {
            JsonObject only = new JsonObject();
            only.addProperty("item", str(in, "item"));
            WebNet.open(p, SCREEN, BookTabs.decorate(p, SCREEN, FindScreen.look(state(p, only), in)), null);
        }
    }

    private static String str(JsonObject in, String key) {
        if (!(in.get(key) instanceof JsonPrimitive v) || !v.isString() || v.getAsString().length() > 64) {
            return "";
        }
        return v.getAsString();
    }

    private static int num(JsonObject in, String key, int def) {
        return in.get(key) instanceof JsonPrimitive v && v.isNumber() ? v.getAsInt() : def;
    }

    private static DirectorySearch.Criteria criteria(ServerPlayer p, JsonObject in) {
        var price = Money.parse(str(in, "maxPrice"));
        int radius = num(in, "radius", 0);
        DirectorySearch.Sort sort = DirectorySearch.Sort.PRICE_ASC;
        for (DirectorySearch.Sort s : DirectorySearch.Sort.values()) {
            if (s.name().equalsIgnoreCase(str(in, "sort"))) {
                sort = s;
            }
        }
        Set<String> ids = new HashSet<>();
        if (in.get("ids") instanceof JsonArray a) {
            for (int i = 0; i < a.size() && i < 256; i++) {
                if (a.get(i) instanceof JsonPrimitive v && v.isString()) {
                    ids.add(v.getAsString());
                }
            }
        }
        // L'origine est toujours la position du joueur vue par le serveur.
        var origin = new DirectorySearch.Origin(p.level().dimension().location().toString(), p.getBlockX(), p.getBlockZ());
        return new DirectorySearch.Criteria(str(in, "item"), price.isPresent() ? price.getAsLong() : null,
                str(in, "owner"), str(in, "dim"), origin,
                radius <= 0 ? null : Math.min(radius, ExchangeConfig.directoryMaxRadius()), sort, ids);
    }

    public static JsonObject state(ServerPlayer p, JsonObject in) {
        var all = StallDirectory.get(p.server).all();
        DirectorySearch.Criteria c = criteria(p, in);
        DirectorySearch.Page page = DirectorySearch.search(all, c, num(in, "page", 0), ExchangeConfig.directoryPageSize(),
                key -> Language.getInstance().getOrDefault(key));
        JsonObject o = new JsonObject();
        o.addProperty("page", page.page());
        o.addProperty("pages", page.totalPages());
        o.addProperty("total", page.total());
        o.addProperty("now", System.currentTimeMillis());
        JsonArray dims = new JsonArray();
        Set<String> seen = new TreeSet<>();
        all.forEach(e -> seen.add(e.dimId()));
        seen.forEach(dims::add);
        o.add("dims", dims);
        JsonArray rows = new JsonArray();
        for (DirectorySearch.Row r : page.rows()) {
            rows.add(row(p, r));
        }
        o.add("rows", rows);
        o.add("plots", PlotJson.announcements(p));
        return o;
    }

    private static JsonObject row(ServerPlayer p, DirectorySearch.Row r) {
        DirectoryEntry e = r.entry();
        DirectoryEntry.Listing l = r.listing();
        JsonObject j = new JsonObject();
        ResourceLocation id = ResourceLocation.tryParse(l.itemId());
        var item = id == null ? null : ForgeRegistries.ITEMS.getValue(id);
        j.add("item", WebJson.item(new ItemStack(item == null || item == Items.AIR ? Items.BARRIER : item)));
        j.addProperty("lot", l.lotSize());
        j.addProperty("priceText", Money.format(l.pricePerLotCents(), Money.locale(p)));
        j.addProperty("mode", l.mode() == OfferMode.BUY ? "buy" : "sell");
        j.addProperty("stock", l.stockLots());
        j.add("owner", WebJson.text(Component.literal(e.ownerName())));
        j.add("stall", WebJson.text(Component.literal(e.stallName())));
        BlockPos pos = e.pos();
        j.addProperty("x", pos.getX());
        j.addProperty("y", pos.getY());
        j.addProperty("z", pos.getZ());
        j.addProperty("dim", e.dimId());
        if (r.distance() != null) {
            j.addProperty("distance", r.distance());
        }
        ResourceLocation dim = ResourceLocation.tryParse(e.dimId());
        ServerLevel level = dim == null ? null : p.server.getLevel(ResourceKey.create(Registries.DIMENSION, dim));
        j.addProperty("loaded", level != null && level.isLoaded(pos));
        j.addProperty("updated", e.updatedAt());
        return j;
    }
}
