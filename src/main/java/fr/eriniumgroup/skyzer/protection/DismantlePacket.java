package fr.eriniumgroup.skyzer.protection;

import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.core.text.Texts;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Intention client : démonter le bloc protégé visé. Toutes les vérifications sont côté serveur. */
public record DismantlePacket(BlockPos pos) {

    private static final Map<UUID, long[]> RATE = new HashMap<>(); // [début de fenêtre, compteur]

    public static void encode(DismantlePacket m, FriendlyByteBuf buf) {
        buf.writeBlockPos(m.pos);
    }

    public static DismantlePacket decode(FriendlyByteBuf buf) {
        return new DismantlePacket(buf.readBlockPos());
    }

    /** Public : appelé aussi par les GameTests. Refus silencieux sauf refus de droit (barre d'action). */
    public static void handle(DismantlePacket m, ServerPlayer p) {
        if (!rateOk(p) || p.isSpectator() || !Guard.near(p, m.pos, 8.0)) {
            return;
        }
        ServerLevel level = p.serverLevel();
        BlockState state = level.getBlockState(m.pos);
        if (!(state.getBlock() instanceof ProtectedBlock block)) {
            return;
        }
        BlockEntity be = level.getBlockEntity(m.pos);
        if (!(be instanceof OwnedBlockEntity owned)) {
            return;
        }
        if (!block.canDismantle(p, owned)) {
            p.displayClientMessage(Texts.tr("protection.not_owner"), true);
            return;
        }
        block.dismantle(level, m.pos, state, owned, p);
        p.displayClientMessage(Texts.tr("protection.dismantled"), true);
    }

    /** Au plus 4 demandes par seconde et par joueur. */
    private static synchronized boolean rateOk(ServerPlayer p) {
        long now = System.currentTimeMillis();
        long[] w = RATE.computeIfAbsent(p.getUUID(), k -> new long[]{now, 0});
        if (now - w[0] >= 1000) {
            w[0] = now;
            w[1] = 0;
        }
        return ++w[1] <= 4;
    }
}
