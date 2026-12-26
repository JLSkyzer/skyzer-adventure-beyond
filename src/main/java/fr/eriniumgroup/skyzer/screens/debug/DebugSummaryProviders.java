package fr.eriniumgroup.skyzer.screens.debug;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.core.progress.ReputationService;
import fr.eriniumgroup.skyzer.core.progress.SkyzerOrder;
import net.minecraft.server.level.ServerPlayer;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.ToLongFunction;

/** Les valeurs de la carte Skyzer, par clé ; la réputation est lue directement (contrat du noyau). */
public final class DebugSummaryProviders {

    public static final String BALANCE = "balance";
    public static final String CONTRACTS_ACTIVE = "contracts_active";
    public static final String MESSENGERS_IN_FLIGHT = "messengers_in_flight";

    private static final Map<String, ToLongFunction<ServerPlayer>> PROVIDERS = new ConcurrentHashMap<>();

    private DebugSummaryProviders() {}

    public static void register(String key, ToLongFunction<ServerPlayer> provider) {
        PROVIDERS.put(key, provider);
    }

    public static boolean isRegistered(String key) {
        return PROVIDERS.containsKey(key);
    }

    /** Retire un fournisseur et le rend, pour qu'un GameTest le remette. */
    public static ToLongFunction<ServerPlayer> clearForTest(String key) {
        return PROVIDERS.remove(key);
    }

    public static DebugSummary build(ServerPlayer p) {
        ReputationService reputations = ReputationService.get(p.server);
        SkyzerOrder[] orders = SkyzerOrder.values();
        long[] reputation = new long[orders.length];
        int[] tiers = new int[orders.length];
        for (int i = 0; i < orders.length; i++) {
            reputation[i] = reputations.get(p.getUUID(), orders[i]);
            tiers[i] = reputations.tier(p.getUUID(), orders[i]);
        }
        return new DebugSummary(value(BALANCE, p), (int) value(CONTRACTS_ACTIVE, p),
                (int) value(MESSENGERS_IN_FLIGHT, p), reputation, tiers);
    }

    private static long value(String key, ServerPlayer p) {
        ToLongFunction<ServerPlayer> provider = PROVIDERS.get(key);
        if (provider == null) {
            return -1;
        }
        try {
            return provider.applyAsLong(p);
        } catch (RuntimeException e) {
            SkyzerBeyond.LOGGER.warn("[skyzer_beyond] F3 card: could not read {}", key, e);
            return -1;
        }
    }
}
