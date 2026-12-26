package fr.eriniumgroup.skyzer.core.network;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.HashSet;
import java.util.Set;

/** Un {@link SimpleChannel} par système (§16). */
public final class SkyzerNetwork {

    private static final Set<String> USED = new HashSet<>();

    private SkyzerNetwork() {}

    public static synchronized SimpleChannel channel(String system, String protocolVersion) {
        if (!USED.add(system)) {
            throw new IllegalStateException("channel already created for system " + system);
        }
        String v = protocolVersion;
        return NetworkRegistry.newSimpleChannel(SkyzerBeyond.id(system), () -> v, v::equals, v::equals);
    }
}
