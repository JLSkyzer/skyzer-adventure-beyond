package fr.eriniumgroup.skyzer.gametest.actionlog;

import fr.eriniumgroup.skyzer.actionlog.ActionLogService;
import fr.eriniumgroup.skyzer.actionlog.ActionRecord;
import fr.eriniumgroup.skyzer.actionlog.ActionType;
import fr.eriniumgroup.skyzer.actionlog.store.StoreQuery;
import fr.eriniumgroup.skyzer.gametest.TestPlayers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.concurrent.TimeUnit;

/** Outils communs aux GameTests du journal des actions. */
final class ActionLogTestSupport {

    private ActionLogTestSupport() {}

    static ActionLogService log(GameTestHelper h) {
        return ActionLogService.get(h.getLevel().getServer())
                .orElseThrow(() -> new IllegalStateException("journal des actions absent"));
    }

    static ServerPlayer player(GameTestHelper h, String name) {
        ServerPlayer p = TestPlayers.join(h, name);
        p.setGameMode(GameType.SURVIVAL);
        return p;
    }

    /** Actions de {@code actor} depuis {@code since}, les plus récentes d'abord (la recherche écrit d'abord la file). */
    static List<ActionRecord> by(GameTestHelper h, String actor, long since) {
        try {
            return log(h).query(new StoreQuery(null, since, System.currentTimeMillis() + 60_000, null,
                    r -> r.actor().equals(actor))).get(20, TimeUnit.SECONDS);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    static List<ActionRecord> of(List<ActionRecord> records, ActionType type) {
        return records.stream().filter(r -> r.type() == type).toList();
    }

    static void need(GameTestHelper h, boolean condition, String message) {
        if (!condition) {
            h.fail(message);
        }
    }

    /** Clic droit sur le dessus d'un bloc, par le vrai chemin du serveur. */
    static void use(ServerPlayer p, BlockPos absolute) {
        ItemStack held = p.getItemInHand(InteractionHand.MAIN_HAND);
        p.gameMode.useItemOn(p, p.serverLevel(), held, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(absolute).add(0, 0.5, 0), Direction.UP, absolute, false));
    }

    /** La structure d'essai peut être générée dans le terrain : vider le volume avant d'y travailler. */
    static void clear(GameTestHelper h) {
        for (BlockPos pos : BlockPos.betweenClosed(0, 1, 0, 2, 5, 2)) {
            h.setBlock(pos, Blocks.AIR);
        }
    }

    /** Retire les objets tombés autour de la structure. */
    static void sweep(GameTestHelper h) {
        h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(h.absolutePos(new BlockPos(1, 2, 1))).inflate(4))
                .forEach(ItemEntity::discard);
    }

    /** Regarde droit vers le bas, au-dessus de la case (1, 2, 1). */
    static void lookDown(GameTestHelper h, ServerPlayer p) {
        BlockPos at = h.absolutePos(new BlockPos(1, 3, 1));
        p.teleportTo(p.serverLevel(), at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 90);
    }

    static void useItem(ServerPlayer p) {
        p.gameMode.useItem(p, p.serverLevel(), p.getItemInHand(InteractionHand.MAIN_HAND), InteractionHand.MAIN_HAND);
    }

    /** Coffre en {@code relative}, rempli par la première case. */
    static BlockPos chest(GameTestHelper h, BlockPos relative, ItemStack content) {
        h.setBlock(relative, Blocks.CHEST);
        ((ChestBlockEntity) h.getBlockEntity(relative)).setItem(0, content);
        return h.absolutePos(relative);
    }

    /** Clé et arguments d'un message, à plat, pour vérifier son contenu sans les fichiers de langue. */
    static String flat(Component c) {
        StringBuilder out = new StringBuilder();
        if (c.getContents() instanceof TranslatableContents t) {
            out.append(t.getKey()).append('(');
            for (Object arg : t.getArgs()) {
                out.append(arg instanceof Component nested ? flat(nested) : String.valueOf(arg)).append(';');
            }
            out.append(')');
        } else {
            out.append(c.getString());
        }
        return out.toString();
    }
}
