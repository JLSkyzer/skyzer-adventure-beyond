package fr.eriniumgroup.skyzer.gametest;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.core.persistence.WorldPaths;
import fr.eriniumgroup.skyzer.economy.*;
import fr.eriniumgroup.skyzer.economy.borne.BorneOps;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

/** Intégrité (M2, tâches 11 et 12) : le solde n'est écrit que par la sauvegarde du jeu. */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class EconomyIntegrityGameTests {

    private EconomyIntegrityGameTests() {}

    @GameTest(template = "empty3x3x3")
    public static void aucuneEcritureForceeDuSolde(GameTestHelper h) throws IOException {
        MinecraftServer s = h.getLevel().getServer();
        EconomyService e = EconomyService.get(s);
        Path f = WorldPaths.root(s).resolve("economy.dat");
        long size = Files.exists(f) ? Files.size(f) : -1, time = Files.exists(f) ? Files.getLastModifiedTime(f).toMillis() : -1;
        UUID a = UUID.randomUUID(), b = UUID.randomUUID();
        SimpleContainer inv = new SimpleContainer(36);
        e.credit(a, 10_000_000, TxType.ADMIN, "t");
        for (int i = 0; i < 50; i++) {
            e.credit(a, 100, TxType.ADMIN, "t");
            e.transfer(a, b, 50, TxType.PAY, "t");
            BorneOps.withdraw(e, a, 10, inv, 36, "t");
            BorneOps.depositAll(e, a, inv, 36, "t");
        }
        long size2 = Files.exists(f) ? Files.size(f) : -1, time2 = Files.exists(f) ? Files.getLastModifiedTime(f).toMillis() : -1;
        if (size != size2 || time != time2) {
            h.fail("le fichier des soldes a été écrit pendant les opérations");
        }
        if (!e.isDirty()) {
            h.fail("le service doit être marqué à sauvegarder");
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void fortuneTrieEtExclut(GameTestHelper h) {
        MinecraftServer s = h.getLevel().getServer();
        EconomyService e = EconomyService.get(s);
        UUID a = UUID.randomUUID(), b = UUID.randomUUID(), c = UUID.randomUUID();
        e.credit(a, 99_999_999_999_000L, TxType.ADMIN, "t");
        e.credit(b, 99_999_999_998_000L, TxType.ADMIN, "t");
        e.credit(c, 99_999_999_997_000L, TxType.ADMIN, "t");
        var top = FortuneRanking.top(s, 100_000);
        int ia = -1, ib = -1;
        for (int i = 0; i < top.size(); i++) {
            if (top.get(i).uuid().equals(a)) ia = i;
            if (top.get(i).uuid().equals(b)) ib = i;
        }
        if (ia < 0 || ib < 0 || ia > ib) {
            h.fail("tri incorrect : " + ia + " / " + ib);
        }
        h.succeed();
    }
}
