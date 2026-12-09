package fr.eriniumgroup.skyzer.protection.zone;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.List;

/** Repousse les hostiles hors des zones {@code REPEL_HOSTILES} : poussée vers l'extérieur, puis téléportation s'ils sont trop avant. */
public final class ZoneRepel {

    /** Un hostile vient d'être repoussé ; {@code edge} est le point du bord de la zone le plus proche (effet des Sentinelles). */
    public static final class Repelled extends Event {
        private final Mob mob;
        private final BlockPos edge;

        public Repelled(Mob mob, BlockPos edge) {
            this.mob = mob;
            this.edge = edge;
        }

        public Mob mob() { return mob; }
        public BlockPos edge() { return edge; }
    }

    private static final int PERIOD = 10, PLAYER_RANGE = 128;
    private static int counter;

    private ZoneRepel() {}

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || ++counter < PERIOD) {
            return;
        }
        counter = 0;
        MinecraftServer server = e.getServer();
        for (Zone z : ZoneService.get(server).all()) {
            if (!z.has(ZoneFlag.REPEL_HOSTILES)) {
                continue;
            }
            ServerLevel level = server.getLevel(z.dim());
            if (level == null || !playerNear(level, z.box())) {
                continue;
            }
            repel(level, z);
        }
    }

    private static boolean playerNear(ServerLevel level, BoundingBox box) {
        BoundingBox wide = box.inflatedBy(PLAYER_RANGE);
        for (ServerPlayer p : level.players()) {
            if (ZoneRules.contains(wide, p.getBlockX(), p.getBlockY(), p.getBlockZ())) {
                return true;
            }
        }
        return false;
    }

    private static void repel(ServerLevel level, Zone z) {
        BoundingBox b = z.box();
        AABB area = new AABB(b.minX() - 4, b.minY(), b.minZ() - 4, b.maxX() + 5, b.maxY() + 1, b.maxZ() + 5);
        List<Mob> mobs = level.getEntitiesOfClass(Mob.class, area, m -> m instanceof Enemy);
        for (Mob m : mobs) {
            double x = m.getX(), zz = m.getZ();
            // distance au bord : positive à l'intérieur, négative à l'extérieur ; l'axe le plus proche d'un bord décide
            double dxMin = x - b.minX(), dxMax = b.maxX() + 1 - x, dzMin = zz - b.minZ(), dzMax = b.maxZ() + 1 - zz;
            double depth = Math.min(Math.min(dxMin, dxMax), Math.min(dzMin, dzMax));
            if (depth < 0) {
                continue;
            }
            // direction vers l'extérieur par l'axe le plus proche d'un bord
            double ox = 0, oz = 0, best = Double.MAX_VALUE;
            if (dxMin < best) { best = dxMin; ox = -1; oz = 0; }
            if (dxMax < best) { best = dxMax; ox = 1; oz = 0; }
            if (dzMin < best) { best = dzMin; ox = 0; oz = -1; }
            if (dzMax < best) { best = dzMax; ox = 0; oz = 1; }
            BlockPos edge = BlockPos.containing(x + ox * best, m.getY(), zz + oz * best);
            if (depth > 1) {
                m.teleportTo(x + ox * (best + 2), m.getY(), zz + oz * (best + 2));
            } else {
                m.setDeltaMovement(new Vec3(ox * 0.8, m.getDeltaMovement().y, oz * 0.8));
                m.hurtMarked = true;
            }
            if (m.getTarget() instanceof ServerPlayer tp && ZoneRules.contains(b, tp.getBlockX(), tp.getBlockY(), tp.getBlockZ())) {
                m.setTarget(null);
            }
            MinecraftForge.EVENT_BUS.post(new Repelled(m, edge));
        }
    }
}
