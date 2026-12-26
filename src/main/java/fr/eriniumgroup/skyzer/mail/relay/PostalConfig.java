package fr.eriniumgroup.skyzer.mail.relay;

import net.minecraftforge.common.ForgeConfigSpec;

/** Section {@code postal} du fichier serveur : Relais postal (§9.5). */
public final class PostalConfig {

    private static ForgeConfigSpec.BooleanValue enabled;
    public static ForgeConfigSpec.IntValue CAPACITY;
    public static ForgeConfigSpec.IntValue MESSAGE_DELAY, MAX_UNREAD;
    private static ForgeConfigSpec.IntValue messageMax, notifyTicks;

    private PostalConfig() {}

    public static void define(ForgeConfigSpec.Builder b) {
        b.push("postal");
        enabled = b.comment("Enables the Post Relay (block, /mail). System deliveries always arrive.")
                .define("enabled", true);
        CAPACITY = b.comment("Number of mails beyond which player messages are refused.")
                .defineInRange("capacity", 100, 1, 1000);
        messageMax = b.defineInRange("messageMaxLength", 256, 1, 1024);
        MESSAGE_DELAY = b.comment("Delay in seconds between two messages from a player to the same recipient.")
                .defineInRange("messageDelaySeconds", 10, 0, 3600);
        MAX_UNREAD = b.comment("Unread messages a player can leave in the mailbox of the same recipient.")
                .defineInRange("maxUnreadPerSender", 5, 1, 1000);
        notifyTicks = b.defineInRange("notifyIntervalTicks", 100, 20, 12000);
        b.pop();
    }

    private static <T> T value(ForgeConfigSpec.ConfigValue<T> v, T def) {
        try {
            return v.get();
        } catch (IllegalStateException | NullPointerException e) {
            return def;
        }
    }

    public static boolean enabled() {
        return value(enabled, true);
    }

    public static int capacity() {
        return value(CAPACITY, 100);
    }

    public static int messageDelaySeconds() {
        return value(MESSAGE_DELAY, 10);
    }

    public static int maxUnreadPerSender() {
        return value(MAX_UNREAD, 5);
    }

    public static int messageMax() {
        return value(messageMax, 256);
    }

    public static int notifyTicks() {
        return value(notifyTicks, 100);
    }
}
