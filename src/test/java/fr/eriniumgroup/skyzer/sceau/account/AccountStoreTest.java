package fr.eriniumgroup.skyzer.sceau.account;

import fr.eriniumgroup.skyzer.sceau.crypto.Credentials;
import fr.eriniumgroup.skyzer.sceau.crypto.ScramClient;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class AccountStoreTest {

    @TempDir
    Path dir;

    static Credentials creds() {
        byte[] k = new byte[32];
        Arrays.fill(k, (byte) 7);
        return new Credentials(new byte[16], 210_000, k, k);
    }

    static SceauAccount account(String name, String ip) {
        return new SceauAccount(name, UUID.nameUUIDFromBytes(name.getBytes()), Optional.of(creds()), 0, ip, 0, 0, ip);
    }

    @Test
    void allerRetour() {
        Path f = dir.resolve("accounts.json");
        AccountStore s = AccountStore.open(f, Runnable::run);
        s.put(account("Steve", "1.2.3.4"));
        s.flush();
        SceauAccount relu = AccountStore.open(f, Runnable::run).byName("STEVE").orElseThrow();
        assertEquals("Steve", relu.name());
        assertEquals(creds(), relu.credentials().orElseThrow());
    }

    @Test
    void codeDeRemiseAZeroRelu() {
        Path f = dir.resolve("accounts.json");
        AccountStore s = AccountStore.open(f, Runnable::run);
        String code = fr.eriniumgroup.skyzer.sceau.crypto.ResetCode.create();
        s.put(account("Steve", "1.2.3.4").withoutCredentials(fr.eriniumgroup.skyzer.sceau.crypto.ResetCode.hash(code)));
        s.flush();
        SceauAccount relu = AccountStore.open(f, Runnable::run).byName("Steve").orElseThrow();
        String garde = relu.resetCode().orElseThrow();
        assertFalse(garde.contains(code));
        assertTrue(fr.eriniumgroup.skyzer.sceau.crypto.ResetCode.matches(" " + code.toLowerCase().replace("-", " "), garde));
        assertFalse(fr.eriniumgroup.skyzer.sceau.crypto.ResetCode.matches("", garde));
        assertTrue(relu.withCredentials(creds()).resetCode().isEmpty(), "le code ne sert qu'une fois");
    }

    @Test
    void fichierInvalideJamaisEcrase() throws IOException {
        Path f = dir.resolve("accounts.json");
        Files.writeString(f, "{ cassé");
        AccountStore s = AccountStore.open(f, Runnable::run);
        assertTrue(s.broken());
        assertThrows(IllegalStateException.class, () -> s.put(account("Steve", "1.2.3.4")));
        s.saveAsync();
        assertEquals("{ cassé", Files.readString(f));
    }

    @Test
    void comptesParIp() {
        AccountStore s = AccountStore.open(dir.resolve("a.json"), Runnable::run);
        s.put(account("A", "1.2.3.4"));
        s.put(account("B", "1.2.3.4"));
        s.put(account("C", "9.9.9.9"));
        assertEquals(2, s.countByRegistrationIp("1.2.3.4"));
    }

    @Test
    void aucunMotDePasseDansLeFichier() throws IOException {
        Path f = dir.resolve("accounts.json");
        AccountStore s = AccountStore.open(f, Runnable::run);
        s.put(new SceauAccount("Steve", UUID.randomUUID(), Optional.of(ScramClient.register("Tr3sS3cret!", new byte[16], 210_000)), 0, "1.2.3.4", 0, 0, "1.2.3.4"));
        s.flush();
        assertFalse(Files.readString(f).contains("Tr3sS3cret!"));
    }
}
