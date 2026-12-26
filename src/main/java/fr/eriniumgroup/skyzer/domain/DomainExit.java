package fr.eriniumgroup.skyzer.domain;

import fr.eriniumgroup.skyzer.essentials.rtp.RtpService;
import fr.eriniumgroup.skyzer.essentials.teleport.TeleportService;
import fr.eriniumgroup.skyzer.essentials.teleport.TeleportTarget;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/** {@code /domaine sortir} : un joueur enfermé chez autrui rejoint la terre libre la plus proche (E5.4). */
public final class DomainExit {

    /** Un Domaine fait au plus quelques centaines de chunks : au-delà, on renonce. */
    private static final int MAX_RADIUS = 48;

    private DomainExit() {}

    public static DomainResult leave(ServerPlayer p) {
        Domain here = DomainIndex.at(p.level().dimension(), p.blockPosition());
        if (here == null) {
            return DomainResult.fail("already_out");
        }
        TeleportTarget t = nearest(p, p.serverLevel());
        if (t == null) {
            return DomainResult.fail("no_exit");
        }
        return TeleportService.start(p, t, "domain_exit", true) ? DomainResult.ok("leaving") : DomainResult.fail("no_exit");
    }

    /** Anneau par anneau autour du joueur : premier chunk libre avec un sol sûr. */
    @Nullable
    static TeleportTarget nearest(ServerPlayer p, ServerLevel level) {
        int cx = p.blockPosition().getX() >> 4, cz = p.blockPosition().getZ() >> 4;
        int tried = 0;
        for (int r = 1; r <= MAX_RADIUS && tried < 24; r++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz += Math.abs(dx) == r ? 1 : 2 * r) {
                    if (DomainIndex.at(level.dimension(), cx + dx, cz + dz) != null || tried++ >= 24) {
                        continue;
                    }
                    BlockPos feet = ground(level, (cx + dx << 4) + 8, (cz + dz << 4) + 8);
                    if (feet != null) {
                        return new TeleportTarget(level.dimension(), Vec3.atBottomCenterOf(feet), p.getYRot(), 0);
                    }
                }
            }
        }
        return null;
    }

    @Nullable
    private static BlockPos ground(ServerLevel level, int x, int z) {
        level.getChunk(x >> 4, z >> 4);
        if (level.dimensionType().hasCeiling()) {
            for (int y = level.getMinBuildHeight() + 1; y < level.getMinBuildHeight() + level.dimensionType().logicalHeight() - 2; y++) {
                BlockPos feet = new BlockPos(x, y, z);
                if (RtpService.isSafe(level, feet)) {
                    return feet;
                }
            }
            return null;
        }
        BlockPos feet = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
        return RtpService.isSafe(level, feet) ? feet : null;
    }
}
