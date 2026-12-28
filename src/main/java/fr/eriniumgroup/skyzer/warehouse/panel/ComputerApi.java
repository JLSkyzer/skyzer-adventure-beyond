package fr.eriniumgroup.skyzer.warehouse.panel;

import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import fr.eriniumgroup.skyzer.warehouse.WarehouseConfig;
import fr.eriniumgroup.skyzer.warehouse.WarehouseService;
import fr.eriniumgroup.skyzer.warehouse.craft.Order;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseNet;
import fr.eriniumgroup.skyzer.warehouse.porter.Pose;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Ce qu'un ordinateur peut demander à un Panneau, sans aucun type OC2R. Tout est refusé tant que son propriétaire ne l'a pas
 * permis : les fabrications sont lancées à son nom. Fil serveur seulement.
 */
public final class ComputerApi {

    /** Au-delà, un ordinateur du jeu ne lit plus la réponse. */
    private static final int MAX_LINES = 512;
    private static final int MAX_COUNT = 1_000_000;

    private ComputerApi() {}

    @Nullable
    private static WarehouseNet net(PanelBlockEntity p) {
        return !p.isRemoved() && p.computers() && p.owner() != null && WarehouseConfig.enabled() && p.getLevel() instanceof ServerLevel l
                ? WarehouseService.get(l.getServer()).net(p) : null;
    }

    private static WarehouseService service(PanelBlockEntity p) {
        return WarehouseService.get(((ServerLevel) p.getLevel()).getServer());
    }

    private static String id(ItemKey k) {
        return BuiltInRegistries.ITEM.getKey(k.item()).toString();
    }

    private static List<Map<String, Object>> list(WarehouseNet net, @Nullable String only) {
        List<Map<String, Object>> out = new ArrayList<>();
        net.stock().entrySet().stream().filter(e -> only == null || id(e.getKey()).equals(only))
                .sorted(Map.Entry.<ItemKey, Long>comparingByValue().reversed()).limit(MAX_LINES).forEach(e -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("item", id(e.getKey()));
                    m.put("name", e.getKey().stack(1).getHoverName().getString());
                    m.put("count", e.getValue());
                    out.add(m);
                });
        return out;
    }

    /** Le stock, le plus nombreux d'abord. */
    public static List<Map<String, Object>> stock(PanelBlockEntity p) {
        WarehouseNet net = net(p);
        return net == null ? List.of() : list(net, null);
    }

    /** Les variantes d'un objet, par son identifiant. */
    public static List<Map<String, Object>> find(PanelBlockEntity p, @Nullable String item) {
        WarehouseNet net = net(p);
        return net == null || item == null ? List.of() : list(net, item);
    }

    /** Lance une fabrication au nom du propriétaire. Elle se prépare en arrière-plan : la suivre avec {@link #orders}. */
    public static Map<String, Object> craft(PanelBlockEntity p, @Nullable String item, int count) {
        WarehouseNet net = net(p);
        ResourceLocation id = item == null ? null : ResourceLocation.tryParse(item);
        Item wanted = id == null ? null : BuiltInRegistries.ITEM.getOptional(id).orElse(null);
        String wrong = net == null ? "computer_disabled" : count < 1 || count > MAX_COUNT ? "bad_count" : wanted == null || wanted == Items.AIR ? "unknown_item" : null;
        if (wrong == null) {
            var asked = service(p).make(p.owner(), p.ownerName(), p, ItemKey.of(new ItemStack(wanted)), count);
            wrong = asked.isDone() && asked.join().count() == 0 ? "refused" : null;
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("ok", wrong == null);
        if (wrong != null) {
            m.put("error", wrong);
        }
        return m;
    }

    public static List<Map<String, Object>> porters(PanelBlockEntity p) {
        WarehouseNet net = net(p);
        List<Map<String, Object>> out = new ArrayList<>();
        if (net == null) {
            return out;
        }
        net.garages.forEach(g -> {
            var porter = service(p).porter(g.storeId());
            if (porter != null) {
                Pose at = porter.motion.at(service(p).now());
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("name", g.nickname());
                m.put("x", Math.floor(at.x()));
                m.put("y", Math.floor(at.y()));
                m.put("z", Math.floor(at.z()));
                m.put("carrying", porter.carrying());
                m.put("job", porter.trip == null ? "idle" : porter.trip.kind.name().toLowerCase(Locale.ROOT));
                m.put("problem", porter.problem.name().toLowerCase(Locale.ROOT));
                out.add(m);
            }
        });
        return out;
    }

    public static List<Map<String, Object>> orders(PanelBlockEntity p) {
        WarehouseNet net = net(p);
        List<Map<String, Object>> out = new ArrayList<>();
        if (net != null) {
            for (Order o : service(p).orders(net)) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("item", id(o.card.result().key()));
                m.put("made", Math.min(o.made, o.wanted()));
                m.put("count", o.wanted());
                m.put("state", o.paused ? "paused" : o.cause.id());
                out.add(m);
            }
        }
        return out;
    }
}
