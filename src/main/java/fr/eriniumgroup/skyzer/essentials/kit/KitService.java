package fr.eriniumgroup.skyzer.essentials.kit;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.core.config.DataDir;
import fr.eriniumgroup.skyzer.core.permission.Perms;
import fr.eriniumgroup.skyzer.core.persistence.JsonFiles;
import fr.eriniumgroup.skyzer.core.persistence.SkyzerData;
import fr.eriniumgroup.skyzer.economy.reward.RewardGranter;
import fr.eriniumgroup.skyzer.essentials.EssentialsPermissions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.Stream;

/** Kits : un fichier par kit dans config/skyzer_beyond/kits/, réclamations en SavedData. */
public final class KitService extends SavedData {

    public enum ClaimResult { OK, UNKNOWN, NO_PERMISSION, COOLDOWN }

    private static final Map<String, Kit> KITS = new TreeMap<>();
    private static boolean loaded;

    private final Map<UUID, Map<String, Long>> claims = new HashMap<>();

    public static KitService get(MinecraftServer server) {
        ensureLoaded();
        return SkyzerData.get(server, "essentials_kits", KitService::load, KitService::new);
    }

    private static Path dir() {
        return DataDir.of("kits");
    }

    private static synchronized void ensureLoaded() {
        if (!loaded) {
            reload();
        }
    }

    public static synchronized int reload() {
        KITS.clear();
        try (Stream<Path> files = Files.list(dir())) {
            files.filter(f -> f.getFileName().toString().endsWith(".json")).forEach(f -> JsonFiles.read(f, Kit.CODEC).ifPresentOrElse(k -> {
                if (Kit.ID.matcher(k.id()).matches() && f.getFileName().toString().equals(k.id() + ".json")) {
                    KITS.put(k.id(), k);
                } else {
                    SkyzerBeyond.LOGGER.error("[skyzer_beyond] kit {}: id invalid or different from the file name", f.getFileName());
                }
            }, () -> SkyzerBeyond.LOGGER.error("[skyzer_beyond] unreadable kit: {}", f.getFileName())));
        } catch (IOException e) {
            SkyzerBeyond.LOGGER.error("[skyzer_beyond] could not read the kits folder: {}", e.toString());
        }
        loaded = true;
        return KITS.size();
    }

    public static synchronized List<Kit> all() {
        ensureLoaded();
        return KITS.values().stream().sorted(Comparator.comparingInt(Kit::order).thenComparing(Kit::id)).toList();
    }

    public static synchronized Optional<Kit> kit(String id) {
        ensureLoaded();
        return Optional.ofNullable(KITS.get(id));
    }

    public static synchronized void put(Kit k) throws IOException {
        JsonFiles.write(dir().resolve(k.id() + ".json"), Kit.CODEC, k);
        KITS.put(k.id(), k);
    }

    public static synchronized boolean delete(String id) throws IOException {
        KITS.remove(id);
        return Files.deleteIfExists(dir().resolve(id + ".json"));
    }

    public static boolean allowed(ServerPlayer p, Kit k) {
        return Perms.get(p, EssentialsPermissions.kit(k.id(), k.defaultAllowed()));
    }

    public List<Kit> allowedFor(ServerPlayer p) {
        return all().stream().filter(k -> allowed(p, k)).toList();
    }

    public long remainingMillis(UUID id, Kit k) {
        return KitClaims.remainingMillis(claims.getOrDefault(id, Map.of()).get(k.id()), System.currentTimeMillis(), k.cooldownSeconds());
    }

    public boolean hasClaimed(UUID id, String kitId) {
        return claims.getOrDefault(id, Map.of()).containsKey(kitId);
    }

    /** Marque un kit comme déjà reçu, sans rien donner. */
    public void markClaimed(UUID id, String kitId) {
        claims.computeIfAbsent(id, x -> new HashMap<>()).put(kitId, System.currentTimeMillis());
        setDirty();
    }

    public ClaimResult claim(ServerPlayer p, String id) {
        return claim(p, id, false);
    }

    /** {@code ignorePermission} : kit de départ, donné quelle que soit la permission. */
    public ClaimResult claim(ServerPlayer p, String id, boolean ignorePermission) {
        Optional<Kit> ok = kit(id);
        if (ok.isEmpty()) {
            return ClaimResult.UNKNOWN;
        }
        Kit k = ok.get();
        if (!ignorePermission && !allowed(p, k)) {
            return ClaimResult.NO_PERMISSION;
        }
        if (remainingMillis(p.getUUID(), k) > 0) {
            return ClaimResult.COOLDOWN;
        }
        claims.computeIfAbsent(p.getUUID(), x -> new HashMap<>()).put(k.id(), System.currentTimeMillis());
        setDirty();
        RewardGranter.grant(p, k.rewards(), "kit:" + k.id());
        return ClaimResult.OK;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        CompoundTag all = new CompoundTag();
        claims.forEach((u, m) -> {
            CompoundTag c = new CompoundTag();
            m.forEach(c::putLong);
            all.put(u.toString(), c);
        });
        tag.put("claims", all);
        return tag;
    }

    public static KitService load(CompoundTag tag) {
        KitService s = new KitService();
        CompoundTag all = tag.getCompound("claims");
        for (String u : all.getAllKeys()) {
            CompoundTag c = all.getCompound(u);
            Map<String, Long> m = new HashMap<>();
            for (String k : c.getAllKeys()) {
                m.put(k, c.getLong(k));
            }
            s.claims.put(UUID.fromString(u), m);
        }
        return s;
    }
}
