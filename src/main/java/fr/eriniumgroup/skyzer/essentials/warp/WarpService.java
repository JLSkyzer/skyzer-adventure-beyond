package fr.eriniumgroup.skyzer.essentials.warp;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.core.config.DataDir;
import fr.eriniumgroup.skyzer.core.permission.Perms;
import fr.eriniumgroup.skyzer.core.persistence.JsonFiles;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.economy.EconomyService;
import fr.eriniumgroup.skyzer.economy.Money;
import fr.eriniumgroup.skyzer.economy.TxResult;
import fr.eriniumgroup.skyzer.economy.TxType;
import fr.eriniumgroup.skyzer.essentials.EssentialsPermissions;
import fr.eriniumgroup.skyzer.essentials.teleport.TeleportService;
import net.minecraft.server.level.ServerPlayer;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.Stream;

/** Warps : un fichier JSON par warp dans config/skyzer_beyond/warps/, relus au démarrage et par /skz warp reload. */
public final class WarpService {

    public enum TravelResult { STARTED, UNKNOWN, NO_PERMISSION, NOT_ENOUGH_MONEY, COOLDOWN }

    private static final WarpService INSTANCE = new WarpService();
    private final Map<String, Warp> warps = new TreeMap<>();
    private boolean loaded;

    public static WarpService get() {
        INSTANCE.ensureLoaded();
        return INSTANCE;
    }

    private Path dir() {
        return DataDir.of("warps");
    }

    private synchronized void ensureLoaded() {
        if (!loaded) {
            reload();
        }
    }

    public synchronized int reload() {
        warps.clear();
        try (Stream<Path> files = Files.list(dir())) {
            files.filter(f -> f.getFileName().toString().endsWith(".json")).forEach(f ->
                    JsonFiles.read(f, Warp.CODEC).ifPresentOrElse(w -> {
                        if (f.getFileName().toString().equals(w.name() + ".json")) {
                            warps.put(w.name(), w);
                        } else {
                            SkyzerBeyond.LOGGER.error("[skyzer_beyond] warp {} : le nom du fichier doit être {}.json", f.getFileName(), w.name());
                        }
                    }, () -> SkyzerBeyond.LOGGER.error("[skyzer_beyond] warp illisible : {}", f.getFileName())));
        } catch (IOException e) {
            SkyzerBeyond.LOGGER.error("[skyzer_beyond] dossier des warps illisible : {}", e.toString());
        }
        loaded = true;
        return warps.size();
    }

    public synchronized Optional<Warp> get(String name) {
        return Optional.ofNullable(warps.get(name));
    }

    public synchronized void put(Warp w) {
        warps.put(w.name(), w);
        try {
            JsonFiles.write(dir().resolve(w.name() + ".json"), Warp.CODEC, w);
        } catch (IOException e) {
            SkyzerBeyond.LOGGER.error("[skyzer_beyond] écriture du warp {} : {}", w.name(), e.toString());
        }
    }

    public synchronized boolean remove(String name) {
        if (warps.remove(name) == null) {
            return false;
        }
        try {
            Files.deleteIfExists(dir().resolve(name + ".json"));
        } catch (IOException e) {
            SkyzerBeyond.LOGGER.error("[skyzer_beyond] suppression du warp {} : {}", name, e.toString());
        }
        return true;
    }

    public synchronized List<Warp> all() {
        return List.copyOf(warps.values());
    }

    public boolean canUse(ServerPlayer p, Warp w) {
        return Perms.get(p, EssentialsPermissions.warp(w.name(), w.isPublic()));
    }

    public List<Warp> visibleTo(ServerPlayer p) {
        return all().stream().filter(w -> canUse(p, w)).toList();
    }

    /** Le coût est débité à la téléportation effective, jamais au départ du délai. */
    public TravelResult travel(ServerPlayer p, String name, boolean cancelOnMove) {
        Optional<Warp> ow = get(name);
        if (ow.isEmpty()) {
            return TravelResult.UNKNOWN;
        }
        Warp w = ow.get();
        if (!canUse(p, w)) {
            return TravelResult.NO_PERMISSION;
        }
        EconomyService eco = EconomyService.get(p.server);
        if (w.costCents() > 0 && eco.balance(p.getUUID()) < w.costCents()) {
            return TravelResult.NOT_ENOUGH_MONEY;
        }
        boolean ok = TeleportService.start(p, w.target(), "warp", cancelOnMove, who -> {
            if (w.costCents() <= 0) {
                return true;
            }
            TxResult r = eco.destroy(who.getUUID(), w.costCents(), TxType.FEE, "warp:" + w.name());
            if (!r.ok()) {
                who.sendSystemMessage(Texts.tr("essentials.warp.not_enough_money", Money.format(w.costCents(), java.util.Locale.FRANCE)));
            }
            return r.ok();
        });
        return ok ? TravelResult.STARTED : TravelResult.COOLDOWN;
    }
}
