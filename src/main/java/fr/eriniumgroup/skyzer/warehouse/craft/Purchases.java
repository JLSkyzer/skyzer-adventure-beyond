package fr.eriniumgroup.skyzer.warehouse.craft;

import com.google.gson.JsonObject;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.messenger.MessengerService;
import fr.eriniumgroup.skyzer.messenger.OrderResult;
import fr.eriniumgroup.skyzer.messenger.TerminalKind;
import fr.eriniumgroup.skyzer.messenger.terminal.AbstractTerminalBlockEntity;
import fr.eriniumgroup.skyzer.messenger.terminal.TerminalHandlers;
import fr.eriniumgroup.skyzer.shop.CartLine;
import fr.eriniumgroup.skyzer.shop.Quote;
import fr.eriniumgroup.skyzer.shop.ShopService;
import fr.eriniumgroup.skyzer.shop.catalog.Article;
import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseNet;
import fr.eriniumgroup.skyzer.warehouse.port.PortBlockEntity;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Acheter au Comptoir ce qui manque à une fabrication (S8.5). Un Messager livre au Terminal de commande du joueur collé à un
 * Importeur de cet Entrepôt. Rien ne s'achète sans son accord sur le prix affiché.
 */
public final class Purchases {

    /**
     * @param total    prix et port, en centimes ; -1 si l'achat n'est pas possible
     * @param why      ce qui l'empêche ; {@code null} si tout va bien
     * @param terminal où le Messager livrera
     */
    public record Offer(List<CartLine> lines, long total, @Nullable Component why, @Nullable UUID terminal) {
        static Offer no(Component why) {
            return new Offer(List.of(), -1, why, null);
        }

        JsonObject json() {
            JsonObject o = new JsonObject();
            o.addProperty("total", total);
            if (why != null) {
                o.add("why", fr.eriniumgroup.skyzer.web.WebJson.text(why));
            }
            return o;
        }
    }

    private Purchases() {}

    /** Ce que coûterait tout ce qui manque ; {@code null} si le Comptoir ne vend pas l'un de ces objets : inutile d'en parler. */
    @Nullable
    public static Offer offer(ServerPlayer p, WarehouseNet net, Map<ItemKey, Long> missing) {
        List<CartLine> lines = new ArrayList<>();
        for (Map.Entry<ItemKey, Long> e : missing.entrySet()) {
            Article a = article(p, e.getKey());
            if (a == null || e.getValue() > Integer.MAX_VALUE) {
                return null;
            }
            lines.add(new CartLine(a.id(), e.getValue().intValue()));
        }
        if (lines.isEmpty()) {
            return null;
        }
        UUID terminal = terminal(p, net);
        if (terminal == null) {
            return Offer.no(Texts.tr("warehouse.buy.no_terminal"));
        }
        long fee = MessengerService.get(p.server).quoteFee(terminal);
        if (fee < 0) {
            return Offer.no(Texts.tr("messenger.error.no_comptoir"));
        }
        Quote q = ShopService.get(p.server).quote(p.getUUID(), lines, fee);
        return q.error().isPresent() ? Offer.no(q.error().get()) : new Offer(lines, q.totalCents(), null, terminal);
    }

    /** Achète si le prix n'a pas monté depuis celui que le joueur a accepté. */
    public static OrderResult buy(ServerPlayer p, Offer now, long accepted) {
        if (now.why() != null || now.terminal() == null) {
            return new OrderResult(false, "", 0, 0, now.why() == null ? Texts.tr("warehouse.order.bad") : now.why());
        }
        if (now.total() > accepted) {
            return new OrderResult(false, "", 0, 0, Texts.tr("warehouse.buy.changed"));
        }
        return MessengerService.get(p.server).placeOrder(now.terminal(), p.getUUID(), now.lines());
    }

    /** Ce que le Comptoir vend. */
    public static Set<ItemKey> sold(MinecraftServer server) {
        Set<ItemKey> out = new HashSet<>();
        ShopService.get(server).catalog().articles().stream().filter(Article::buyable).map(Purchases::key).filter(Objects::nonNull).forEach(out::add);
        return out;
    }

    /** L'objet livré ; {@code null} si le mod n'est plus là. Un outil neuf porte déjà des données, comme dans une recette. */
    @Nullable
    private static ItemKey key(Article a) {
        Item item = ForgeRegistries.ITEMS.getValue(a.item());
        if (item == null || item == Items.AIR) {
            return null;
        }
        ItemStack s = new ItemStack(item);
        a.nbt().ifPresent(t -> s.setTag(t.copy()));
        return ItemKey.of(s);
    }

    @Nullable
    private static Article article(ServerPlayer p, ItemKey k) {
        return ShopService.get(p.server).catalog().articles().stream().filter(a -> a.buyable() && k.equals(key(a))).findFirst().orElse(null);
    }

    @Nullable
    private static UUID terminal(ServerPlayer p, WarehouseNet net) {
        for (PortBlockEntity port : net.ports) {
            var at = port.getBlockPos().relative(port.to());
            if (!port.exporter() && port.getLevel() != null && port.getLevel().isLoaded(at) && port.allowed() && port.getLevel().getBlockEntity(at) instanceof AbstractTerminalBlockEntity t
                    && t.kind() == TerminalKind.ORDER && !t.isPublic() && TerminalHandlers.mayUse(p, t)) {
                return t.terminalId();
            }
        }
        return null;
    }
}
