package fr.eriniumgroup.skyzer.essentials.kit;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.core.text.Formats;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.economy.reward.ItemReward;
import fr.eriniumgroup.skyzer.web.WebActionRouter;
import fr.eriniumgroup.skyzer.web.WebJson;
import fr.eriniumgroup.skyzer.web.WebNet;
import fr.eriniumgroup.skyzer.web.WebScreens;
import fr.eriniumgroup.skyzer.web.WebSessions;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/** Écran {@code kits} : page pure, ouverte par /kits ou, avec position, par le Présentoir à kits (M12bis). */
public final class KitScreens {

    public static final String DISPLAY_BLOCK = "skyzer_beyond:presentoir_kits";

    private KitScreens() {}

    public static void declare() {
        WebScreens.declare("kits", "skyzer_beyond.essentials.kits.");
        WebActionRouter.register("kits", "claim", KitScreens::onClaim);
    }

    public static void open(ServerPlayer p, @Nullable BlockPos pos) {
        WebNet.open(p, "kits", state(p), pos);
    }

    private static JsonObject state(ServerPlayer p) {
        KitService svc = KitService.get(p.server);
        JsonArray list = new JsonArray();
        for (Kit k : svc.allowedFor(p)) {
            JsonObject o = new JsonObject();
            o.addProperty("id", k.id());
            o.add("icon", WebJson.item(k.icon()));
            JsonObject names = new JsonObject();
            for (Map.Entry<String, String> e : k.name().entrySet()) {
                names.addProperty(e.getKey(), e.getValue());
            }
            o.add("name", names);
            JsonArray items = new JsonArray();
            k.rewards().stream().filter(r -> r instanceof ItemReward).forEach(r -> {
                ItemReward ir = (ItemReward) r;
                var item = ForgeRegistries.ITEMS.getValue(ir.item());
                if (item != null) {
                    items.add(WebJson.item(new ItemStack(item, Math.min(ir.count(), 64))));
                }
            });
            o.add("items", items);
            long rem = svc.remainingMillis(p.getUUID(), k);
            o.addProperty("once", rem == Long.MAX_VALUE);
            o.addProperty("remainingMs", rem == Long.MAX_VALUE ? -1 : rem);
            o.addProperty("remainingText", rem <= 0 || rem == Long.MAX_VALUE ? "" : Formats.duration(rem).getString());
            list.add(o);
        }
        JsonObject out = new JsonObject();
        out.add("kits", list);
        return out;
    }

    private static void onClaim(ServerPlayer p, JsonObject in) {
        if (!Guard.realPlayer(p) || !in.has("id") || !in.get("id").isJsonPrimitive()) {
            return;
        }
        String id = in.get("id").getAsString();
        if (!Kit.ID.matcher(id).matches()) {
            return;
        }
        var pos = WebSessions.pos(p);
        if (pos.isPresent()) {
            var key = ForgeRegistries.BLOCKS.getKey(p.level().getBlockState(pos.get()).getBlock());
            if (!Guard.near(p, p.level().dimension(), pos.get(), 8) || key == null || !key.toString().equals(DISPLAY_BLOCK)) {
                return;
            }
        }
        KitService.ClaimResult r = KitService.get(p.server).claim(p, id);
        switch (r) {
            case OK -> p.sendSystemMessage(Texts.tr("essentials.kit.claimed", id));
            case COOLDOWN -> p.sendSystemMessage(Texts.tr("essentials.kit.cooldown", id));
            default -> p.sendSystemMessage(Texts.tr("essentials.kit.unknown", id));
        }
        WebNet.push(p, "kits", state(p));
    }
}
