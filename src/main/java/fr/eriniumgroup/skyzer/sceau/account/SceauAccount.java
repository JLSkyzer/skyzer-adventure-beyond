package fr.eriniumgroup.skyzer.sceau.account;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fr.eriniumgroup.skyzer.sceau.crypto.Credentials;

import java.util.Base64;
import java.util.Optional;
import java.util.UUID;

/**
 * Un compte du Sceau. Sans identifiants : compte remis à zéro par le staff, le joueur se réinscrit avec le code reçu.
 *
 * @param resetCode empreinte de ce code, jamais le code
 * @param failures essais ratés depuis la dernière entrée en jeu
 */
public record SceauAccount(String name, UUID uuid, Optional<Credentials> credentials, long registeredAt,
                           String registrationIp, long lastAuthAt, long lastSeenAt, String lastIp, Optional<String> resetCode, int failures) {

    public SceauAccount(String name, UUID uuid, Optional<Credentials> credentials, long registeredAt, String registrationIp,
                        long lastAuthAt, long lastSeenAt, String lastIp) {
        this(name, uuid, credentials, registeredAt, registrationIp, lastAuthAt, lastSeenAt, lastIp, Optional.empty(), 0);
    }

    private static final Codec<byte[]> BASE64 = Codec.STRING.comapFlatMap(s -> {
        try {
            return com.mojang.serialization.DataResult.success(Base64.getDecoder().decode(s));
        } catch (IllegalArgumentException e) {
            return com.mojang.serialization.DataResult.error(() -> "invalid base64");
        }
    }, b -> Base64.getEncoder().encodeToString(b));

    private static final Codec<Credentials> CREDENTIALS = RecordCodecBuilder.<Raw>create(i -> i.group(
            BASE64.fieldOf("salt").forGetter(Raw::salt),
            Codec.INT.fieldOf("iterations").forGetter(Raw::iterations),
            BASE64.fieldOf("stored_key").forGetter(Raw::storedKey),
            BASE64.fieldOf("server_key").forGetter(Raw::serverKey)).apply(i, Raw::new))
            .comapFlatMap(r -> {
                try {
                    return com.mojang.serialization.DataResult.success(new Credentials(r.salt, r.iterations, r.storedKey, r.serverKey));
                } catch (IllegalArgumentException e) {
                    return com.mojang.serialization.DataResult.error(e::getMessage);
                }
            }, c -> new Raw(c.salt(), c.iterations(), c.storedKey(), c.serverKey()));

    private record Raw(byte[] salt, int iterations, byte[] storedKey, byte[] serverKey) {}

    public static final Codec<SceauAccount> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("name").forGetter(SceauAccount::name),
            net.minecraft.core.UUIDUtil.STRING_CODEC.fieldOf("uuid").forGetter(SceauAccount::uuid),
            CREDENTIALS.optionalFieldOf("credentials").forGetter(SceauAccount::credentials),
            Codec.LONG.fieldOf("registered_at").forGetter(SceauAccount::registeredAt),
            Codec.STRING.fieldOf("registration_ip").forGetter(SceauAccount::registrationIp),
            Codec.LONG.fieldOf("last_auth_at").forGetter(SceauAccount::lastAuthAt),
            Codec.LONG.fieldOf("last_seen_at").forGetter(SceauAccount::lastSeenAt),
            Codec.STRING.fieldOf("last_ip").forGetter(SceauAccount::lastIp),
            Codec.STRING.optionalFieldOf("reset_code").forGetter(SceauAccount::resetCode),
            Codec.INT.optionalFieldOf("failures", 0).forGetter(SceauAccount::failures)).apply(i, SceauAccount::new));

    public SceauAccount withoutCredentials(String resetCode) {
        return new SceauAccount(name, uuid, Optional.empty(), registeredAt, registrationIp, lastAuthAt, lastSeenAt, lastIp, Optional.of(resetCode), failures);
    }

    public SceauAccount withCredentials(Credentials c) {
        return new SceauAccount(name, uuid, Optional.of(c), registeredAt, registrationIp, lastAuthAt, lastSeenAt, lastIp, Optional.empty(), failures);
    }

    public SceauAccount authenticated(long now, String ip) {
        return new SceauAccount(name, uuid, credentials, registeredAt, registrationIp, now, now, ip, resetCode, failures);
    }

    public SceauAccount seen(long now, String ip) {
        return new SceauAccount(name, uuid, credentials, registeredAt, registrationIp, lastAuthAt, now, ip, resetCode, failures);
    }

    public SceauAccount withFailures(int n) {
        return new SceauAccount(name, uuid, credentials, registeredAt, registrationIp, lastAuthAt, lastSeenAt, lastIp, resetCode, n);
    }
}
