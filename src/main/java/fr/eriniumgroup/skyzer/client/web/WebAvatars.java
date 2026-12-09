package fr.eriniumgroup.skyzer.client.web;

import net.minecraft.client.Minecraft;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.Base64;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

/**
 * Têtes de joueurs servies aux pages par {@code mod://skyzer_beyond/avatar/<uuid>.png}. M0b n'en fournit aucune : M8
 * enregistre {@code client.profile.AvatarIcons::png}. Sans fournisseur : un PNG transparent 1×1.
 */
public final class WebAvatars {

    private static final Logger LOG = LogManager.getLogger("skyzer-web");
    /** PNG transparent 1×1. */
    public static final byte[] BLANK = Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNkYPhfDwAChwGA60e6kgAAAABJRU5ErkJggg==");

    private static volatile Function<UUID, byte[]> provider;
    private static final Set<UUID> REPORTED = new HashSet<>();

    private WebAvatars() {}

    public static void setProvider(Function<UUID, byte[]> p) {
        if (provider != null) {
            LOG.warn("[web] fournisseur d'avatars remplacé");
        }
        provider = p;
    }

    /** À appeler sur le fil de rendu. */
    public static byte[] png(UUID uuid) {
        Function<UUID, byte[]> p = provider;
        if (p == null) {
            return BLANK;
        }
        try {
            byte[] b = p.apply(uuid);
            return b == null || b.length == 0 ? BLANK : b;
        } catch (RuntimeException e) {
            synchronized (REPORTED) {
                if (REPORTED.add(uuid)) {
                    LOG.warn("[web] avatar de {} non rendu", uuid, e);
                }
            }
            return BLANK;
        }
    }

    static boolean onRenderThread() {
        return Minecraft.getInstance().isSameThread();
    }
}
