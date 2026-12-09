package fr.eriniumgroup.skyzer.sceau.account;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fr.eriniumgroup.skyzer.core.persistence.JsonFiles;
import fr.eriniumgroup.skyzer.sceau.policy.NamePolicy;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;

/**
 * Comptes du Sceau dans {@code accounts.json}, écrit atomiquement à chaque changement sur un exécuteur dédié. Un fichier
 * présent mais illisible n'est <b>jamais</b> écrasé : le magasin est alors {@link #broken()} et refuse toute écriture.
 */
public final class AccountStore {

    private static final Logger LOG = LogManager.getLogger("skyzer_beyond");
    static final Codec<List<SceauAccount>> FILE_CODEC = RecordCodecBuilder.<FileFormat>create(i -> i.group(
            Codec.INT.fieldOf("format").forGetter(FileFormat::format),
            SceauAccount.CODEC.listOf().fieldOf("accounts").forGetter(FileFormat::accounts)).apply(i, FileFormat::new))
            .xmap(FileFormat::accounts, l -> new FileFormat(1, l));

    private record FileFormat(int format, List<SceauAccount> accounts) {}

    private final Path file;
    private final Executor io;
    private final Map<String, SceauAccount> accounts = new ConcurrentHashMap<>();
    private final boolean broken;
    private volatile CompletableFuture<Void> last = CompletableFuture.completedFuture(null);

    private AccountStore(Path file, Executor io, boolean broken) {
        this.file = file;
        this.io = io;
        this.broken = broken;
    }

    public static AccountStore open(Path file, Executor io) {
        if (!Files.exists(file)) {
            return new AccountStore(file, io, false);
        }
        Optional<List<SceauAccount>> read = JsonFiles.read(file, FILE_CODEC);
        if (read.isEmpty()) {
            LOG.error("[sceau] {} est illisible : le Sceau refuse les connexions à compte et n'écrira rien par-dessus", file);
            return new AccountStore(file, io, true);
        }
        AccountStore s = new AccountStore(file, io, false);
        read.get().forEach(a -> s.accounts.put(NamePolicy.key(a.name()), a));
        return s;
    }

    public boolean broken() {
        return broken;
    }

    public Optional<SceauAccount> byName(String anyCase) {
        return Optional.ofNullable(accounts.get(NamePolicy.key(anyCase)));
    }

    public void put(SceauAccount a) {
        requireWritable();
        accounts.put(NamePolicy.key(a.name()), a);
        saveAsync();
    }

    public boolean remove(String anyCase) {
        requireWritable();
        boolean removed = accounts.remove(NamePolicy.key(anyCase)) != null;
        if (removed) {
            saveAsync();
        }
        return removed;
    }

    public int countByRegistrationIp(String ip) {
        int n = 0;
        for (SceauAccount a : accounts.values()) {
            if (a.registrationIp().equals(ip)) {
                n++;
            }
        }
        return n;
    }

    public List<SceauAccount> all() {
        return new ArrayList<>(accounts.values());
    }

    private void requireWritable() {
        if (broken) {
            throw new IllegalStateException("magasin des comptes illisible : écriture refusée");
        }
    }

    /** Instantané pris sur l'appelant, écrit sur l'exécuteur dédié ; la dernière version gagne. */
    public synchronized void saveAsync() {
        if (broken) {
            return;
        }
        List<SceauAccount> snapshot = all();
        last = last.thenRunAsync(() -> {
            try {
                JsonFiles.write(file, FILE_CODEC, snapshot);
            } catch (Exception e) {
                LOG.error("[sceau] écriture de {} impossible : {}", file, e.toString());
            }
        }, io);
    }

    /** Attend l'écriture en cours (arrêt du serveur). */
    public void flush() {
        last.join();
    }
}
