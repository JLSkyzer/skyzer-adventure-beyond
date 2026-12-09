package fr.eriniumgroup.skyzer.essentials.warp;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.economy.Money;
import fr.eriniumgroup.skyzer.web.WebActionRouter;
import fr.eriniumgroup.skyzer.web.WebJson;
import fr.eriniumgroup.skyzer.web.WebNet;
import fr.eriniumgroup.skyzer.web.WebScreens;
import fr.eriniumgroup.skyzer.web.WebSessions;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;
import java.util.Map;

/** Écran des warps : page pure, ouverte par /warps ou (avec position) par l'Arche de voyage (M12bis). */
public final class WarpScreen {

    public static final String SCREEN = "warps";
    public static final String ARCHE_BLOCK = "skyzer_beyond:arche_voyage";

    private WarpScreen() {}

    public static void declare() {
        WebScreens.declare("warps", "skyzer_beyond.essentials.warps.");
        WebActionRouter.register(SCREEN, "travel", WarpScreen::onTravel);
    }

    public static void open(ServerPlayer p, @Nullable BlockPos pos) {
        JsonObject init = new JsonObject();
        JsonArray list = new JsonArray();
        for (Warp w : WarpService.get().visibleTo(p)) {
            JsonObject o = new JsonObject();
            o.addProperty("name", w.name());
            o.add("icon", WebJson.item(w.icon()));
            w.image().ifPresent(i -> o.addProperty("image", i));
            JsonObject desc = new JsonObject();
            for (Map.Entry<String, String> e : w.description().entrySet()) {
                desc.addProperty(e.getKey(), e.getValue());
            }
            o.add("description", desc);
            o.addProperty("costText", w.costCents() > 0 ? Money.format(w.costCents(), Locale.ENGLISH) : "");
            o.addProperty("costCents", w.costCents());
            list.add(o);
        }
        init.add("warps", list);
        WebNet.open(p, SCREEN, init, pos);
    }

    private static void onTravel(ServerPlayer p, JsonObject in) {
        if (!Guard.realPlayer(p) || !in.has("name") || !in.get("name").isJsonPrimitive()) {
            return;
        }
        String name = in.get("name").getAsString();
        if (!Warp.NAME.matcher(name).matches()) {
            return;
        }
        boolean cancelOnMove = true;
        var pos = WebSessions.pos(p);
        if (pos.isPresent()) {
            var key = ForgeRegistries.BLOCKS.getKey(p.level().getBlockState(pos.get()).getBlock());
            if (!Guard.near(p, p.level().dimension(), pos.get(), 8) || key == null || !key.toString().equals(ARCHE_BLOCK)) {
                return;
            }
            cancelOnMove = false;
        }
        WarpService.TravelResult r = WarpService.get().travel(p, name, cancelOnMove);
        switch (r) {
            case NOT_ENOUGH_MONEY -> p.sendSystemMessage(Texts.tr("essentials.warp.not_enough_money", ""));
            case NO_PERMISSION, UNKNOWN -> p.sendSystemMessage(Texts.tr("essentials.warp.unknown", name));
            default -> { }
        }
    }
}
