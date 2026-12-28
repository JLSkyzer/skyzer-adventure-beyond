package fr.eriniumgroup.skyzer.essentials.transfer;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UuidSwapTest {

    private static final UUID A = UUID.nameUUIDFromBytes("OfflinePlayer:Ancien".getBytes()), B = UUID.nameUUIDFromBytes("OfflinePlayer:Nouveau".getBytes());

    @Test void texte() {
        byte[] d = ("{\"" + A + "\":1,\"" + B + "\":2,\"" + A.toString().replace("-", "") + "\":3}").getBytes();
        assertEquals(3, new UuidSwap(A, B).apply(d));
        assertEquals("{\"" + B + "\":1,\"" + A + "\":2,\"" + B.toString().replace("-", "") + "\":3}", new String(d));
    }

    @Test void mondeEntier(@TempDir Path world) throws Exception {
        CompoundTag bag = new CompoundTag();
        bag.putUUID("UUID", A);
        bag.putInt("gold", 7);
        CompoundTag shared = new CompoundTag();
        shared.putUUID("owner", A);
        shared.putLong("OtherMost", B.getMostSignificantBits());
        shared.putLong("OtherLeast", B.getLeastSignificantBits());
        shared.putString(A.toString(), "x");
        Files.createDirectories(world.resolve("playerdata"));
        Files.createDirectories(world.resolve("skyzer_beyond/sceau"));
        Files.createDirectories(world.resolve("region"));
        Files.createDirectories(world.resolve("stats"));
        NbtIo.writeCompressed(bag, world.resolve("playerdata/" + A + ".dat").toFile());
        NbtIo.writeCompressed(shared, world.resolve("skyzer_beyond/crews.dat").toFile());
        Files.writeString(world.resolve("stats/" + A + ".json"), "{}");
        Files.writeString(world.resolve("stats/" + B + ".json"), "[]");
        Files.writeString(world.resolve("skyzer_beyond/sceau/accounts.json"), A.toString());
        Files.writeString(world.resolve("region/r.0.0.mca"), A.toString());

        Path backup = world.resolve("skyzer_beyond/transfers/essai");
        assertTrue(WorldTransfer.run(world, A, B, backup) >= 4);

        assertFalse(Files.exists(world.resolve("playerdata/" + A + ".dat")));
        CompoundTag moved = NbtIo.readCompressed(world.resolve("playerdata/" + B + ".dat").toFile());
        assertEquals(B, moved.getUUID("UUID"));
        assertEquals(7, moved.getInt("gold"));
        CompoundTag s = NbtIo.readCompressed(world.resolve("skyzer_beyond/crews.dat").toFile());
        assertEquals(B, s.getUUID("owner"));
        assertEquals(A, new UUID(s.getLong("OtherMost"), s.getLong("OtherLeast")));
        assertTrue(s.contains(B.toString()));
        assertEquals("{}", Files.readString(world.resolve("stats/" + B + ".json")));
        assertEquals("[]", Files.readString(world.resolve("stats/" + A + ".json")));
        // le mot de passe de chacun reste au sien ; les blocs du monde ne sont pas touchés
        assertEquals(A.toString(), Files.readString(world.resolve("skyzer_beyond/sceau/accounts.json")));
        assertEquals(A.toString(), Files.readString(world.resolve("region/r.0.0.mca")));
        assertTrue(Files.exists(backup.resolve("playerdata/" + A + ".dat")));

        // refaire l'échange l'annule
        WorldTransfer.run(world, A, B, world.resolve("skyzer_beyond/transfers/retour"));
        assertEquals(A, NbtIo.readCompressed(world.resolve("playerdata/" + A + ".dat").toFile()).getUUID("UUID"));
    }
}
