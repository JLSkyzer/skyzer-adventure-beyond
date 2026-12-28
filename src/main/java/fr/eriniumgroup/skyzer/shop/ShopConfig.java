package fr.eriniumgroup.skyzer.shop;

import fr.eriniumgroup.skyzer.economy.EconomyConfig;
import net.minecraftforge.common.ForgeConfigSpec;

/** Réglages du Comptoir (section {@code shop} du fichier serveur). */
public final class ShopConfig {

    public static ForgeConfigSpec.BooleanValue ENABLED;
    public static ForgeConfigSpec.IntValue PAGE_SIZE, MAX_CART_LINES, ORDERS_HISTORY, RESTOCK_PERCENT, SALES_RETURN_PERCENT, DAILY_SELL_LIMIT;

    private ShopConfig() {}

    public static void define(ForgeConfigSpec.Builder b) {
        b.push("shop");
        ENABLED = b.comment("Enables the Skyzer Counter.").define("enabled", true);
        PAGE_SIZE = b.comment("Articles per page in the Counter's list.").defineInRange("pageSize", 12, 4, 48);
        MAX_CART_LINES = b.comment("Maximum lines in a cart.").defineInRange("maxCartLines", 32, 1, 256);
        ORDERS_HISTORY = b.comment("Orders kept per player in the history.").defineInRange("ordersHistory", 50, 10, 500);
        RESTOCK_PERCENT = b.comment("Share of a limited stock that comes back every day (percent, 0: never). Overridden by market.restockPerDay of an article.")
                .defineInRange("dailyRestockPercent", 20, 0, 100);
        SALES_RETURN_PERCENT = b.comment("Share of what players sell that goes back into the limited stock of the same article (percent).")
                .defineInRange("salesReturnPercent", 50, 0, 100);
        DAILY_SELL_LIMIT = b.comment("Items a player may sell per article and per day (0: no limit). Overridden by market.dailySellLimit of an article.")
                .defineInRange("dailySellLimit", 256, 0, 1_000_000);
        b.pop();
    }

    public static boolean enabled() {
        try {
            return ENABLED.get() && EconomyConfig.enabled();
        } catch (RuntimeException e) {
            return true;
        }
    }

    private static int value(ForgeConfigSpec.IntValue v, int def) {
        try {
            return v.get();
        } catch (RuntimeException e) {
            return def;
        }
    }

    public static int restockPercent() {
        return value(RESTOCK_PERCENT, 20);
    }

    public static int salesReturnPercent() {
        return value(SALES_RETURN_PERCENT, 50);
    }

    public static int dailySellLimit() {
        return value(DAILY_SELL_LIMIT, 256);
    }

    public static int pageSize() {
        try {
            return PAGE_SIZE.get();
        } catch (RuntimeException e) {
            return 12;
        }
    }

    public static int maxCartLines() {
        try {
            return MAX_CART_LINES.get();
        } catch (RuntimeException e) {
            return 32;
        }
    }

    public static int ordersHistory() {
        try {
            return ORDERS_HISTORY.get();
        } catch (RuntimeException e) {
            return 50;
        }
    }
}
