package fr.eriniumgroup.skyzer.screens;

import net.minecraftforge.common.ForgeConfigSpec;

import java.util.List;

/** Section {@code screens} de {@code skyzer_beyond-client.toml} : écrans hors jeu (§13, §15). */
public final class ScreensClientConfig {

    public static ForgeConfigSpec.BooleanValue ENABLED, LOADING_ANIMATIONS, TITLE_ENABLED, PAUSE_ENABLED, MENUS_ENABLED, INVENTORY_ENABLED, TAB_ENABLED, SERVER_BUTTON, F3_CARDS, MESSENGER_ARRIVALS, FOLLOWED_QUEST,
            TOASTS, TOAST_SOUNDS, PAGE_NOTES, DAMAGE_SIGNAL, PAGE_ANIMATIONS;
    public static ForgeConfigSpec.ConfigValue<String> SERVER_NAME, SERVER_ADDRESS;
    public static ForgeConfigSpec.ConfigValue<List<? extends String>> LINKS;

    private ScreensClientConfig() {}

    public static void define(ForgeConfigSpec.Builder b) {
        b.push("screens");
        ENABLED = b.comment("False: Minecraft's own title screen, menus, player list and F3.").define("enabled", true);
        LOADING_ANIMATIONS = b.comment("False: still loading and title scene (applied at the next launch).")
                .define("loadingAnimations", true);
        TITLE_ENABLED = b.comment("False: Minecraft's title screen.").define("titleEnabled", true);
        PAUSE_ENABLED = b.comment("False: Minecraft's pause menu.").define("pauseEnabled", true);
        MENUS_ENABLED = b.comment("False: Minecraft's look for its options and other menus.").define("menusEnabled", true);
        INVENTORY_ENABLED = b.comment("False: Minecraft's look for the survival and creative inventory, without the side buttons.")
                .define("inventoryEnabled", true);
        TAB_ENABLED = b.comment("False: Minecraft's player list.").define("playerListEnabled", true);
        SERVER_BUTTON = b.comment("Direct server button on the title screen.").define("serverButton", true);
        SERVER_NAME = b.comment("Name shown on that button.").define("serverName", "Skyzer Adventure");
        SERVER_ADDRESS = b.comment("Server address; empty: hidden button.").define("serverAddress", "");
        LINKS = b.comment("Title screen links: \"<translation key or text>|<https address>\".")
                .defineListAllowEmpty(List.of("links"), List::of, o -> o instanceof String);
        F3_CARDS = b.comment("F3 shown as Skyzer cards.").define("f3Cards", true);
        MESSENGER_ARRIVALS = b.comment("A line on screen when a Messenger arrives.").define("messengerArrivals", true);
        FOLLOWED_QUEST = b.comment("The followed quest, on the left of the screen.").define("followedQuest", true);
        TOASTS = b.comment("Skyzer alerts in the top right corner. False: they are still listed on the Alerts screen.").define("toasts", true);
        TOAST_SOUNDS = b.comment("Sound of these alerts.").define("toastSounds", true);
        PAGE_NOTES = b.comment("Chat and game messages shown over a full-window page.").define("pageNotes", true);
        DAMAGE_SIGNAL = b.comment("Red edges and hearts when hurt while a full-window page is open.").define("damageSignal", true);
        PAGE_ANIMATIONS = b.comment("Movement in the pages of this mod.").define("pageAnimations", true);
        b.pop();
    }

    /** Vrai tant que le fichier n'est pas chargé (valeurs par défaut). */
    public static boolean get(ForgeConfigSpec.BooleanValue value) {
        try {
            return value.get();
        } catch (RuntimeException e) {
            return true;
        }
    }
}
