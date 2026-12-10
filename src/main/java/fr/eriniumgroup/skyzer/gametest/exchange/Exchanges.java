package fr.eriniumgroup.skyzer.gametest.exchange;

import fr.eriniumgroup.skyzer.economy.EconomyService;
import fr.eriniumgroup.skyzer.economy.TxType;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Aides communes aux GameTests des échanges. */
final class Exchanges {

    private Exchanges() {}

    static void need(GameTestHelper h, boolean ok, String message) {
        if (!ok) {
            h.fail(message);
        }
    }

    static EconomyService eco(GameTestHelper h) {
        return EconomyService.get(h.getLevel().getServer());
    }

    static void fund(GameTestHelper h, ServerPlayer p, long cents) {
        eco(h).credit(p.getUUID(), cents, TxType.REWARD, "test");
    }

    static long money(GameTestHelper h, ServerPlayer p) {
        return eco(h).balance(p.getUUID());
    }

    static int count(ServerPlayer p, Item item) {
        int n = 0;
        for (ItemStack s : p.getInventory().items) {
            if (s.is(item)) {
                n += s.getCount();
            }
        }
        return n;
    }
}
