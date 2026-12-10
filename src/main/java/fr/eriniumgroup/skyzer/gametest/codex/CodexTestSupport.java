package fr.eriniumgroup.skyzer.gametest.codex;

import com.google.gson.JsonParser;
import fr.eriniumgroup.skyzer.codex.CodexCollection;
import fr.eriniumgroup.skyzer.gametest.TestPlayers;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.Direction;

/** Outils communs aux essais du Codex et de la connexion. */
final class CodexTestSupport {

    static final String TEST_ID = "m9_test";

    private CodexTestSupport() {}

    /** Collection d'essai : titre de M8 toujours défini par défaut, plan = un diamant. */
    static CodexCollection collection() {
        String page = "{\"title\":{\"fr_fr\":\"Titre\",\"en_us\":\"Title\"},\"text\":{\"fr_fr\":\"Texte\",\"en_us\":\"Text\"}}";
        return CodexCollection.parse(JsonParser.parseString("{\"id\":\"" + TEST_ID + "\",\"title\":{\"fr_fr\":\"Essai\","
                + "\"en_us\":\"Test\"},\"theme\":\"seve\",\"fragments\":[" + page + "," + page + "," + page + "],"
                + "\"rewards\":{\"lore_pages\":[" + page + "],\"title\":\"allie_seve\","
                + "\"plan\":{\"item\":\"minecraft:diamond\"},\"eclats\":500,\"xp\":10}}"), TEST_ID);
    }

    static void check(boolean condition, String message) {
        if (!condition) {
            throw new GameTestAssertException(message);
        }
    }

    static void hold(ServerPlayer p, ItemStack stack) {
        p.setItemInHand(InteractionHand.MAIN_HAND, stack);
    }

    static void use(ServerPlayer p) {
        p.getMainHandItem().use(p.level(), p, InteractionHand.MAIN_HAND);
    }

    static int count(ServerPlayer p, net.minecraft.world.item.Item item) {
        int n = 0;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            ItemStack s = p.getInventory().getItem(i);
            if (s.is(item)) {
                n += s.getCount();
            }
        }
        return n;
    }

    /** Clic droit sur le bloc posé à la position absolue. */
    static void click(ServerPlayer p, BlockPos pos) {
        p.level().getBlockState(pos).use(p.level(), p, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
    }

    /** Messages reçus depuis le dernier appel dont la clé est celle-ci. */
    static long received(ServerPlayer p, String key) {
        return TestPlayers.systemMessages(p).stream().filter(c -> hasKey(c, key)).count();
    }

    private static boolean hasKey(Component c, String key) {
        return c.getContents() instanceof TranslatableContents t && t.getKey().equals(key);
    }
}
