package fr.eriniumgroup.skyzer.contracts.web;

import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import fr.eriniumgroup.skyzer.chronicles.book.BookTabs;
import fr.eriniumgroup.skyzer.contracts.ContractService;
import fr.eriniumgroup.skyzer.contracts.ContractsConfig;
import fr.eriniumgroup.skyzer.contracts.RerollResult;
import fr.eriniumgroup.skyzer.contracts.model.Contract;
import fr.eriniumgroup.skyzer.contracts.profile.CosmeticService;
import fr.eriniumgroup.skyzer.contracts.profile.TitleService;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.warehouse.WarehouseService;
import fr.eriniumgroup.skyzer.web.WebActionRouter;
import fr.eriniumgroup.skyzer.web.WebNet;
import fr.eriniumgroup.skyzer.web.WebSessions;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;

import javax.annotation.Nullable;
import java.util.*;

/** La page des Contrats : ouverture, actions (toutes revérifiées ici) et différences. */
public final class ContractsScreen {

    public static final String SCREEN = "contracts";
    private static final String ID = "[a-z0-9_]{1,48}";
    private static int notices;

    private ContractsScreen() {}

    public static void register() {
        WebActionRouter.registerOpen(SCREEN, (p, in) -> open(p, null));
        WebActionRouter.register(SCREEN, "init", (p, in) -> push(p));
        WebActionRouter.register(SCREEN, "reroll", (p, in) -> contract(in).ifPresent(id -> reroll(p, SCREEN, id)));
        WebActionRouter.register(SCREEN, "deliver", (p, in) -> contract(in).ifPresent(id -> deliver(p, id)));
        WebActionRouter.register(SCREEN, "warehouse", (p, in) -> contract(in).ifPresent(id -> fromWarehouse(p, SCREEN, id)));
        WebActionRouter.register(SCREEN, "title.set", (p, in) -> choose(p, in, (player, id) ->
                TitleService.get(player.server).setActive(player, id)));
        WebActionRouter.register(SCREEN, "particle.set", (p, in) -> choose(p, in, (player, id) ->
                CosmeticService.get(player.server).setActiveParticle(player.getUUID(), id)));
        WebActionRouter.register(SCREEN, "frame.set", (p, in) -> choose(p, in, (player, id) ->
                CosmeticService.get(player.server).setActiveFrame(player.getUUID(), id)));
    }

    public static void open(ServerPlayer p, @Nullable BlockPos pos) {
        if (!Guard.realPlayer(p)) {
            return;
        }
        if (!ContractsConfig.enabled()) {
            p.sendSystemMessage(Texts.tr("contracts.disabled"));
            return;
        }
        WebNet.open(p, SCREEN, BookTabs.decorate(p, SCREEN, new JsonObject()), pos);
    }

    private static boolean usable(ServerPlayer p) {
        return ContractsConfig.enabled() && Guard.realPlayer(p);
    }

    private static void push(ServerPlayer p) {
        if (!usable(p)) {
            return;
        }
        ContractService.get(p.server).contractsOf(p);
        WebNet.push(p, SCREEN, BookTabs.decorate(p, SCREEN, ContractsViews.contracts(p)));
    }

    static Optional<UUID> contract(JsonObject in) {
        if (in.get("contract") instanceof JsonPrimitive v && v.isString() && v.getAsString().length() == 36) {
            try {
                return Optional.of(UUID.fromString(v.getAsString()));
            } catch (IllegalArgumentException e) {
                return Optional.empty();
            }
        }
        return Optional.empty();
    }

    static void reroll(ServerPlayer p, String screen, UUID contract) {
        if (!usable(p)) {
            return;
        }
        RerollResult result = ContractService.get(p.server).reroll(p, contract);
        if (!result.ok()) {
            notice(p, screen, "contracts.ui.reroll." + result.name().toLowerCase(Locale.ROOT), false);
        }
    }

    static void deliver(ServerPlayer p, UUID contract) {
        if (usable(p)) {
            ContractService.get(p.server).deliver(p, contract);
        }
    }

    /** Un Porteur de l'Entrepôt apporte ce qui manque. */
    static void fromWarehouse(ServerPlayer p, String screen, UUID contract) {
        if (usable(p)) {
            boolean sent = WarehouseService.get(p.server).contracts().send(p, contract).count() > 0;
            notice(p, screen, sent ? "contracts.ui.warehouse.sent" : "contracts.ui.warehouse.none", sent);
            changed(p, java.util.List.of(contract));
        }
    }

    private static void notice(ServerPlayer p, String screen, String key, boolean good) {
        JsonObject patch = new JsonObject();
        JsonObject n = new JsonObject();
        n.addProperty("seq", ++notices);
        n.addProperty("key", key);
        n.addProperty("good", good);
        patch.add("notice", n);
        WebNet.patch(p, screen, patch);
    }

    private interface Choice {
        boolean apply(ServerPlayer p, @Nullable String id);
    }

    private static void choose(ServerPlayer p, JsonObject in, Choice choice) {
        if (!usable(p)) {
            return;
        }
        JsonElement raw = in.get("id");
        String id = null;
        if (raw instanceof JsonPrimitive v && v.isString() && v.getAsString().matches(ID)) {
            id = v.getAsString();
        } else if (!(raw instanceof JsonNull)) {
            return;
        }
        if (choice.apply(p, id)) {
            JsonObject patch = new JsonObject();
            patch.add("profile", ContractsViews.profile(p));
            WebNet.patch(p, SCREEN, patch);
        }
    }

    /** Différence envoyée à l'écran des Contrats ouvert (tableau ou plaque) quand des Contrats changent. */
    public static void changed(ServerPlayer p, Collection<UUID> ids) {
        String screen = WebSessions.current(p).orElse(null);
        boolean board = SCREEN.equals(screen);
        if (!board && !PlaqueScreen.SCREEN.equals(screen)) {
            return;
        }
        var order = board ? null : PlaqueScreen.orderOf(p).orElse(null);
        if (!board && order == null) {
            return;
        }
        List<Contract> list = ContractsViews.sorted(p, order);
        Map<UUID, Contract> byId = new HashMap<>();
        list.forEach(c -> byId.put(c.id, c));
        JsonObject cards = new JsonObject();
        for (UUID id : ids) {
            Contract c = byId.get(id);
            cards.add(id.toString(), c == null ? JsonNull.INSTANCE : ContractsViews.card(p, c));
        }
        JsonObject patch = new JsonObject();
        patch.add("contracts", cards);
        patch.add("order", ContractsViews.order(list));
        patch.add("reroll", ContractsViews.reroll(p));
        // un Contrat rempli peut avoir donné de la réputation et débloqué un titre
        JsonObject orders = new JsonObject();
        for (var s : fr.eriniumgroup.skyzer.core.progress.SkyzerOrder.values()) {
            if (board || s == order) {
                orders.add(s.id(), ContractsViews.reputation(p, s));
            }
        }
        patch.add("orders", orders);
        if (board) {
            patch.add("profile", ContractsViews.profile(p));
        }
        WebNet.patch(p, screen, patch);
    }
}
