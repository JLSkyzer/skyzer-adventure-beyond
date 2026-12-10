package fr.eriniumgroup.skyzer.exchange;

import net.minecraftforge.common.ForgeConfigSpec;

/** Section {@code exchange} du fichier serveur : trade, Étals, ordres d'achat, annuaire (§9). */
public final class ExchangeConfig {

    private static ForgeConfigSpec.BooleanValue enabled, crossDimension;
    private static ForgeConfigSpec.IntValue maxDistance, requestSeconds, slots, relockTicks, maxOffers, maxLot, maxLots,
            nameMax, expiryDays, maxPerPlayer, maxQuantity, pageSize, maxRadius;
    private static ForgeConfigSpec.LongValue maxUnitPrice;

    private ExchangeConfig() {}

    public static void define(ForgeConfigSpec.Builder b) {
        b.push("exchange");
        enabled = b.comment("Active les échanges entre joueurs (trade, Étals, ordres d'achat).").define("enabled", true);
        maxUnitPrice = b.comment("Prix maximal d'un lot ou d'une unité, en centimes.")
                .defineInRange("maxUnitPriceCents", 1_000_000_000L, 1L, 1_000_000_000L);
        b.push("trade");
        maxDistance = b.comment("Distance maximale en blocs pour un échange ; -1 = partout.")
                .defineInRange("maxDistance", -1, -1, 30_000_000);
        crossDimension = b.comment("Autorise l'échange entre deux dimensions.").define("crossDimension", true);
        requestSeconds = b.defineInRange("requestSeconds", 60, 5, 600);
        slots = b.comment("Cases offertes par joueur.").defineInRange("slots", 12, 1, 12);
        relockTicks = b.comment("Délai après une modification avant de pouvoir valider, en ticks.")
                .defineInRange("relockTicks", 60, 0, 600);
        b.pop();
        b.push("stall");
        maxOffers = b.defineInRange("maxOffers", 12, 1, 12);
        maxLot = b.defineInRange("maxLotSize", 576, 1, 2304);
        maxLots = b.defineInRange("maxLotsPerPurchase", 64, 1, 64);
        nameMax = b.defineInRange("nameMaxLength", 32, 1, 64);
        b.pop();
        b.push("orders");
        expiryDays = b.defineInRange("expiryDays", 7, 1, 365);
        maxPerPlayer = b.defineInRange("maxPerPlayer", 10, 1, 100);
        maxQuantity = b.defineInRange("maxQuantity", 100_000, 1, 1_000_000);
        b.pop();
        b.push("directory");
        pageSize = b.defineInRange("pageSize", 20, 1, 20);
        maxRadius = b.defineInRange("maxRadius", 10_000, 1, 30_000_000);
        b.pop();
        b.pop();
    }

    /** Valeur du fichier, ou le défaut tant que la configuration du serveur n'est pas chargée. */
    private static <T> T value(ForgeConfigSpec.ConfigValue<T> v, T def) {
        try {
            return v.get();
        } catch (IllegalStateException e) {
            return def;
        }
    }

    public static boolean enabled() {
        return value(enabled, true);
    }

    public static long maxUnitPrice() {
        return value(maxUnitPrice, 1_000_000_000L);
    }

    public static boolean tradeCrossDimension() {
        return value(crossDimension, true);
    }

    public static int tradeMaxDistance() {
        return value(maxDistance, -1);
    }

    public static int tradeRequestSeconds() {
        return value(requestSeconds, 60);
    }

    public static int tradeSlots() {
        return value(slots, 12);
    }

    public static int tradeRelockTicks() {
        return value(relockTicks, 60);
    }

    public static int stallMaxOffers() {
        return value(maxOffers, 12);
    }

    public static int stallMaxLot() {
        return value(maxLot, 576);
    }

    public static int stallMaxLots() {
        return value(maxLots, 64);
    }

    public static int stallNameMax() {
        return value(nameMax, 32);
    }

    public static int orderExpiryDays() {
        return value(expiryDays, 7);
    }

    public static int orderMaxPerPlayer() {
        return value(maxPerPlayer, 10);
    }

    public static int orderMaxQuantity() {
        return value(maxQuantity, 100_000);
    }

    public static int directoryPageSize() {
        return value(pageSize, 20);
    }

    public static int directoryMaxRadius() {
        return value(maxRadius, 10_000);
    }
}
