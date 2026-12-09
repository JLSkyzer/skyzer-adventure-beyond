package fr.eriniumgroup.skyzer.shop;

import net.minecraftforge.common.ForgeConfigSpec;

/** Réglages du Comptoir (section {@code shop} du fichier serveur). */
public final class ShopConfig {

    public static ForgeConfigSpec.BooleanValue ENABLED;
    public static ForgeConfigSpec.IntValue PAGE_SIZE, MAX_CART_LINES, ORDERS_HISTORY;

    private ShopConfig() {}

    public static void define(ForgeConfigSpec.Builder b) {
        b.push("shop");
        ENABLED = b.comment("Active le Comptoir skyzéen.").define("enabled", true);
        PAGE_SIZE = b.comment("Articles par page dans la liste du Comptoir.").defineInRange("pageSize", 12, 4, 48);
        MAX_CART_LINES = b.comment("Lignes maximales d'un panier.").defineInRange("maxCartLines", 32, 1, 256);
        ORDERS_HISTORY = b.comment("Commandes gardées par joueur dans l'historique.").defineInRange("ordersHistory", 50, 10, 500);
        b.pop();
    }

    public static boolean enabled() {
        try {
            return ENABLED.get();
        } catch (RuntimeException e) {
            return true;
        }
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
