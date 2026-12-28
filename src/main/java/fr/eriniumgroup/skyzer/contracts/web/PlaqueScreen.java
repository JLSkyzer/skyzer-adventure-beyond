package fr.eriniumgroup.skyzer.contracts.web;

import com.google.gson.JsonObject;
import fr.eriniumgroup.skyzer.contracts.ContractService;
import fr.eriniumgroup.skyzer.contracts.ContractsConfig;
import fr.eriniumgroup.skyzer.contracts.block.OrderPlaqueBlock;
import fr.eriniumgroup.skyzer.contracts.model.Contract;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.core.progress.SkyzerOrder;
import fr.eriniumgroup.skyzer.web.WebActionRouter;
import fr.eriniumgroup.skyzer.web.WebNet;
import fr.eriniumgroup.skyzer.web.WebSessions;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Optional;
import java.util.UUID;

/** La page d'une Plaque d'Ordre. L'Ordre vient toujours du bloc, jamais de la page. */
public final class PlaqueScreen {

    public static final String SCREEN = "plaque_ordre";
    private static final double REACH = 8.0;

    private PlaqueScreen() {}

    public static void register() {
        WebActionRouter.register(SCREEN, "init", (p, in) -> push(p));
        WebActionRouter.register(SCREEN, "reroll", (p, in) -> ContractsScreen.contract(in)
                .filter(id -> ofPlaque(p, id)).ifPresent(id -> ContractsScreen.reroll(p, SCREEN, id)));
        WebActionRouter.register(SCREEN, "warehouse", (p, in) -> ContractsScreen.contract(in)
                .filter(id -> ofPlaque(p, id)).ifPresent(id -> ContractsScreen.fromWarehouse(p, SCREEN, id)));
        WebActionRouter.register(SCREEN, "deliver", (p, in) -> ContractsScreen.contract(in)
                .filter(id -> ofPlaque(p, id)).ifPresent(id -> ContractsScreen.deliver(p, id)));
    }

    public static void open(ServerPlayer p, BlockPos pos) {
        if (Guard.realPlayer(p) && ContractsConfig.enabled()) {
            WebNet.open(p, SCREEN, new JsonObject(), pos);
        }
    }

    /** L'Ordre de la plaque ouverte, si le joueur est toujours devant. */
    static Optional<SkyzerOrder> orderOf(ServerPlayer p) {
        BlockPos pos = WebSessions.pos(p).orElse(null);
        if (pos == null || !Guard.near(p, pos, REACH)) {
            return Optional.empty();
        }
        BlockState state = p.serverLevel().getBlockState(pos);
        return state.getBlock() instanceof OrderPlaqueBlock
                ? Optional.of(state.getValue(OrderPlaqueBlock.ORDER).order()) : Optional.empty();
    }

    private static boolean ofPlaque(ServerPlayer p, UUID contract) {
        SkyzerOrder order = orderOf(p).orElse(null);
        return order != null && ContractService.get(p.server).listOf(p.getUUID()).stream()
                .anyMatch((Contract c) -> c.id.equals(contract) && c.order == order);
    }

    private static void push(ServerPlayer p) {
        if (!ContractsConfig.enabled() || !Guard.realPlayer(p)) {
            return;
        }
        orderOf(p).ifPresent(order -> {
            ContractService.get(p.server).contractsOf(p);
            WebNet.push(p, SCREEN, ContractsViews.plaqueState(p, order));
        });
    }
}
