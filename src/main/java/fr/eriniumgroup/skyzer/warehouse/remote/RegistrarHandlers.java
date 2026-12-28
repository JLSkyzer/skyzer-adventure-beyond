package fr.eriniumgroup.skyzer.warehouse.remote;

import fr.eriniumgroup.skyzer.warehouse.WarehouseRight;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.warehouse.WarehouseAccess;
import fr.eriniumgroup.skyzer.warehouse.WarehouseLinks;
import fr.eriniumgroup.skyzer.warehouse.WarehouseService;
import fr.eriniumgroup.skyzer.warehouse.craft.CraftHandlers;
import fr.eriniumgroup.skyzer.warehouse.WarehouseSounds;
import fr.eriniumgroup.skyzer.web.WebActionRouter;
import fr.eriniumgroup.skyzer.web.WebNet;
import fr.eriniumgroup.skyzer.web.WebSessions;
import java.util.UUID;
import java.util.function.BiConsumer;
import net.minecraft.SharedConstants;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** Page du Terminal d'enregistrement : lier une puce, la nommer, la colorer, la révoquer. */
public final class RegistrarHandlers {

    public static final String SCREEN = "warehouse_registrar";
    private static final int NAME_LENGTH = 24;

    private RegistrarHandlers() {}

    public static void register() {
        reg("link", (p, c) -> {
            Inventory inv = p.getInventory();
            for (int i = 0; i < inv.getContainerSize(); i++) {
                if (inv.getItem(i).getItem() instanceof ChipItem && c.links.of(inv.getItem(i)) == null) {
                    link(p, c.at, inv.getItem(i));
                    return;
                }
            }
            CraftHandlers.say(p, SCREEN, Texts.tr("warehouse.chip.none"), false);
        });
        reg("name", (p, c) -> edit(p, c, c.link == null ? null : c.link.named(clean(string(c.in, "name")), c.link.color())));
        reg("color", (p, c) -> edit(p, c, c.link == null || !(c.in.get("color") instanceof JsonPrimitive v && v.isNumber()) ? null : c.link.named(c.link.name(), v.getAsInt())));
        reg("revoke", (p, c) -> {
            if (c.link != null) {
                c.links.revoke(c.link.id());
            }
        });
    }

    private record Ctx(RegistrarBlockEntity at, WarehouseLinks links, @Nullable Link link, JsonObject in) {}

    private static void reg(String action, BiConsumer<ServerPlayer, Ctx> body) {
        WebActionRouter.register(SCREEN, action, (p, in) -> {
            RegistrarBlockEntity at = WebSessions.pos(p).map(pos -> p.level().getBlockEntity(pos)).filter(RegistrarBlockEntity.class::isInstance).map(RegistrarBlockEntity.class::cast).orElse(null);
            if (at == null || !Guard.near(p, p.level().dimension(), at.getBlockPos(), 8.0) || !WarehouseAccess.may(p, at, WarehouseRight.MANAGE)) {
                WebNet.close(p, SCREEN);
                return;
            }
            WarehouseLinks links = WarehouseService.get(p.server).links();
            Link l = links.of(at.storeId()).stream().filter(x -> x.id().toString().equals(string(in, "id"))).findFirst().orElse(null);
            body.accept(p, new Ctx(at, links, l, in));
            WebNet.patch(p, SCREEN, state(p, at));
        });
    }

    /** Le vrai nom vit au serveur ; la puce que le joueur a sur lui en reçoit une copie, pour la reconnaître. */
    private static void edit(ServerPlayer p, Ctx c, @Nullable Link now) {
        if (now == null) {
            return;
        }
        c.links.set(now);
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            if (now.id().equals(ChipItem.id(inv.getItem(i)))) {
                ChipItem.write(inv.getItem(i), now);
            }
        }
    }

    /** Lie une puce de cette pile. Une puce encore valable garde son Entrepôt. */
    public static void link(ServerPlayer p, RegistrarBlockEntity at, ItemStack chips) {
        WarehouseLinks links = WarehouseService.get(p.server).links();
        if (links.of(chips) != null) {
            WarehouseAccess.refuse(p, "warehouse.chip.taken");
            return;
        }
        Link l = links.create(at);
        if (l == null) {
            WarehouseAccess.refuse(p, "warehouse.chip.many");
            return;
        }
        ItemStack one = chips.split(1);
        one.setTag(null);
        ChipItem.write(one, l);
        if (!p.getInventory().add(one)) {
            p.drop(one, false);
        }
        p.displayClientMessage(Texts.tr("warehouse.chip.done"), true);
        p.level().playSound(null, at.getBlockPos(), WarehouseSounds.LINK.get(), SoundSource.BLOCKS, 1F, 1.2F);
    }

    public static void open(ServerPlayer p, RegistrarBlockEntity at) {
        WebNet.open(p, SCREEN, state(p, at), at.getBlockPos());
    }

    private static JsonObject state(ServerPlayer p, RegistrarBlockEntity at) {
        WarehouseLinks links = WarehouseService.get(p.server).links();
        Inventory inv = p.getInventory();
        int blank = 0;
        for (int i = 0; i < inv.getContainerSize(); i++) {
            blank += inv.getItem(i).getItem() instanceof ChipItem && links.of(inv.getItem(i)) == null ? inv.getItem(i).getCount() : 0;
        }
        JsonArray chips = new JsonArray();
        for (Link l : links.of(at.storeId())) {
            JsonObject x = new JsonObject();
            x.addProperty("id", l.id().toString());
            x.addProperty("name", l.name());
            x.addProperty("color", l.color());
            chips.add(x);
        }
        JsonObject o = new JsonObject();
        o.addProperty("status", at.status().id());
        o.addProperty("blank", blank);
        o.add("chips", chips);
        return o;
    }

    private static String clean(String s) {
        String n = SharedConstants.filterText(s).strip();
        return n.length() > NAME_LENGTH ? n.substring(0, NAME_LENGTH) : n;
    }

    private static String string(JsonObject in, String k) {
        return in.get(k) instanceof JsonPrimitive v && v.isString() && v.getAsString().length() <= 256 ? v.getAsString() : "";
    }
}
